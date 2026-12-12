package tools.senko.opencord.domain.command

import androidx.compose.runtime.Immutable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import tools.senko.opencord.rest.models.command.ApiCommand
import tools.senko.opencord.rest.models.command.ApiCommandIndex
import tools.senko.opencord.rest.models.command.ApiCommandOption
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl

/**
 * A slash command as the user runs it: a command with subcommands is one entry per subcommand
 * ("group add"), like Discord lists them.
 */
@Immutable
data class DomainCommand(
    val applicationId: Long,
    val applicationName: String,
    val applicationIconUrl: String?,
    /** The command with its subcommand group and subcommand, separated by spaces */
    val name: String,
    val description: String,
    /** The subcommand group and/or subcommand to nest the options in, with their option types */
    val path: List<Pair<String, Int>>,
    val options: List<DomainCommandOption>,
    /** The command as the index gave it, sent back whole */
    val raw: JsonObject,
)

@Immutable
data class DomainCommandOption(
    val type: Type,
    val name: String,
    val description: String,
    val required: Boolean,
    val choices: List<Choice>,
    val autocomplete: Boolean,
    val channelTypes: List<Int>,
    val minValue: Double?,
    val maxValue: Double?,
    val minLength: Int?,
    val maxLength: Int?,
) {
    enum class Type(val value: Int) {
        String(3), Integer(4), Boolean(5), User(6), Channel(7), Role(8), Mentionable(9), Number(10), Attachment(11);

        companion object {
            fun of(value: Int) = entries.firstOrNull { it.value == value }
        }
    }

    @Immutable
    data class Choice(val name: String, val value: JsonPrimitive)
}

object Commands {
    private const val SUB_COMMAND = 1
    private const val SUB_COMMAND_GROUP = 2
    private const val CHAT_INPUT = 1

    private val json = Json { ignoreUnknownKeys = true }

    /** The slash commands in [index], one per subcommand, sorted by name */
    fun fromIndex(index: ApiCommandIndex): List<DomainCommand> {
        val apps = index.applications.associateBy { it.id.value }
        return index.commands.mapNotNull { raw ->
            val command = runCatching { json.decodeFromJsonElement(ApiCommand.serializer(), raw) }.getOrNull()
                ?: return@mapNotNull null
            if (command.type != CHAT_INPUT) return@mapNotNull null
            val app = apps[command.applicationId.value]
            val iconUrl = app?.icon?.let { DiscordCdnServiceImpl.getApplicationIconUrl(app.id.value, it) }

            fun entry(path: List<ApiCommandOption>, options: List<ApiCommandOption>, description: String) = DomainCommand(
                applicationId = command.applicationId.value,
                applicationName = app?.name.orEmpty(),
                applicationIconUrl = iconUrl,
                name = (listOf(command.name) + path.map { it.name }).joinToString(" "),
                description = description,
                path = path.map { it.name to it.type },
                options = options.mapNotNull { it.toDomain() },
                raw = raw,
            )

            val subcommands = command.options.filter { it.type == SUB_COMMAND || it.type == SUB_COMMAND_GROUP }
            if (subcommands.isEmpty()) {
                listOf(entry(emptyList(), command.options, command.description))
            } else {
                subcommands.flatMap { sub ->
                    if (sub.type == SUB_COMMAND) {
                        listOf(entry(listOf(sub), sub.options, sub.description))
                    } else {
                        sub.options.filter { it.type == SUB_COMMAND }
                            .map { leaf -> entry(listOf(sub, leaf), leaf.options, leaf.description) }
                    }
                }
            }
        }.flatten().sortedBy { it.name }
    }

    /** Commands whose name starts with what's typed first, then those that contain it */
    fun search(commands: List<DomainCommand>, query: String): List<DomainCommand> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return commands
        val starts = commands.filter { it.name.startsWith(q) }
        val contains = commands.filter { q in it.name && it !in starts }
        return starts + contains
    }

    /**
     * What's typed for an option, as the value to send, or null when it isn't valid for it
     * (not a number, out of range, too short...). Users, channels, roles and attachments are
     * picked rather than typed: their value is the id as given.
     */
    fun value(option: DomainCommandOption, text: String): JsonPrimitive? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        return when (option.type) {
            DomainCommandOption.Type.String -> {
                if (option.minLength != null && trimmed.length < option.minLength) return null
                if (option.maxLength != null && trimmed.length > option.maxLength) return null
                JsonPrimitive(trimmed)
            }
            DomainCommandOption.Type.Integer -> {
                val n = trimmed.toLongOrNull() ?: return null
                if (!inRange(option, n.toDouble())) return null
                JsonPrimitive(n)
            }
            DomainCommandOption.Type.Number -> {
                val n = trimmed.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
                if (!inRange(option, n)) return null
                JsonPrimitive(n)
            }
            DomainCommandOption.Type.Boolean -> trimmed.toBooleanStrictOrNull()?.let { JsonPrimitive(it) }
            else -> JsonPrimitive(trimmed)
        }
    }

    /** How a choice's or autocomplete answer's value reads, to compare and show it */
    fun display(value: JsonPrimitive): String =
        value.booleanOrNull?.toString() ?: value.longOrNull?.toString() ?: value.doubleOrNull?.toString() ?: value.content

    private fun inRange(option: DomainCommandOption, n: Double) =
        (option.minValue == null || n >= option.minValue) && (option.maxValue == null || n <= option.maxValue)

    private fun ApiCommandOption.toDomain(): DomainCommandOption? {
        val type = DomainCommandOption.Type.of(type) ?: return null
        return DomainCommandOption(
            type = type,
            name = name,
            description = description,
            required = required,
            choices = choices.map { DomainCommandOption.Choice(it.name, it.value) },
            autocomplete = autocomplete,
            channelTypes = channelTypes,
            minValue = minValue,
            maxValue = maxValue,
            minLength = minLength,
            maxLength = maxLength,
        )
    }
}
