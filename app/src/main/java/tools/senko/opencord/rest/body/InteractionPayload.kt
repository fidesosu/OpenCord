package tools.senko.opencord.rest.body

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Builds the bodies of `POST /interactions`, shaped like the official clients' (see
 * InteractionPayloadTest for what each one looks like).
 */
object InteractionPayload {
    const val TYPE_COMMAND = 2
    const val TYPE_COMPONENT = 3
    const val TYPE_AUTOCOMPLETE = 4
    const val TYPE_MODAL_SUBMIT = 5

    /** Where an interaction happens and who sends it */
    data class Context(
        val applicationId: Long,
        val guildId: Long?,
        val channelId: Long,
        val sessionId: String,
        val nonce: String,
    )

    /** A button press ([values] null) or a select menu choice */
    fun component(
        context: Context,
        messageId: Long,
        messageFlags: Int,
        componentType: Int,
        customId: String,
        values: List<String>? = null,
    ): JsonObject = base(TYPE_COMPONENT, context) {
        put("message_flags", messageFlags)
        put("message_id", messageId.toString())
        putJsonObject("data") {
            put("component_type", componentType)
            put("custom_id", customId)
            if (values != null) {
                put("type", componentType)
                putJsonArray("values") { values.forEach { add(JsonPrimitive(it)) } }
            }
        }
    }

    /**
     * A slash command: [command] is the command as the command index gave it, [options] the
     * filled-in options (nested in their subcommands, see [CommandOptions]).
     */
    fun command(
        context: Context,
        command: JsonObject,
        options: JsonArray,
        attachments: JsonArray = JsonArray(emptyList()),
        autocomplete: Boolean = false,
    ): JsonObject = base(if (autocomplete) TYPE_AUTOCOMPLETE else TYPE_COMMAND, context) {
        putJsonObject("data") {
            command["version"]?.let { put("version", it) }
            command["id"]?.let { put("id", it) }
            command["guild_id"]?.let { put("guild_id", it) }
            command["name"]?.let { put("name", it) }
            command["type"]?.let { put("type", it) }
            put("options", options)
            put("application_command", command)
            put("attachments", attachments)
        }
    }

    /** A filled-in form ([values] by the text inputs' custom ids) */
    fun modalSubmit(
        context: Context,
        modalId: Long,
        customId: String,
        values: List<Pair<String, String>>,
    ): JsonObject = base(TYPE_MODAL_SUBMIT, context) {
        putJsonObject("data") {
            put("id", modalId.toString())
            put("custom_id", customId)
            putJsonArray("components") {
                for ((inputId, value) in values) {
                    add(
                        buildJsonObject {
                            put("type", 1)
                            putJsonArray("components") {
                                add(
                                    buildJsonObject {
                                        put("type", 4)
                                        put("custom_id", inputId)
                                        put("value", value)
                                    },
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    private fun base(type: Int, context: Context, block: JsonObjectBuilder.() -> Unit): JsonObject = buildJsonObject {
        put("type", type)
        put("application_id", context.applicationId.toString())
        context.guildId?.let { put("guild_id", it.toString()) }
        put("channel_id", context.channelId.toString())
        put("session_id", context.sessionId)
        put("nonce", context.nonce)
        block()
    }
}

/** A command's filled-in options, nested in their subcommand (and group) like Discord wants them */
object CommandOptions {
    /**
     * [path] is the subcommand group and/or subcommand names (empty for a plain command), [values]
     * the leaf options in order, as `{type, name, value}` objects (see [option]).
     */
    fun nest(path: List<Pair<String, Int>>, values: List<JsonObject>): JsonArray {
        var inner: List<JsonElement> = values
        for ((name, type) in path.asReversed()) {
            inner = listOf(
                buildJsonObject {
                    put("type", type)
                    put("name", name)
                    put("options", JsonArray(inner))
                },
            )
        }
        return JsonArray(inner)
    }

    fun option(type: Int, name: String, value: JsonElement, focused: Boolean = false): JsonObject = buildJsonObject {
        put("type", type)
        put("name", name)
        put("value", value)
        if (focused) put("focused", true)
    }
}
