package tools.senko.opencord.ui.viewmodel

import androidx.compose.runtime.Immutable
import tools.senko.opencord.domain.channel.DomainChannel
import tools.senko.opencord.domain.command.DomainCommand
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.user.DomainUser

/** Something to insert for the word being typed: @user, #channel or :emoji: */
@Immutable
sealed interface Suggestion {
    val key: String

    /** What's put in the input */
    val display: String

    /** What's sent to Discord in its place */
    val raw: String

    data class User(val user: DomainUser, val nick: String?) : Suggestion {
        override val key get() = "u${user.id}"
        override val display get() = "@${user.username}"
        override val raw get() = "<@${user.id}>"
    }

    data class Channel(val channel: DomainChannel) : Suggestion {
        override val key get() = "c${channel.id}"
        override val display get() = "#${channel.name}"
        override val raw get() = "<#${channel.id}>"
    }

    /** @everyone or @here: sent as typed */
    data class MassMention(val name: String) : Suggestion {
        override val key get() = "m$name"
        override val display get() = "@$name"
        override val raw get() = "@$name"
    }

    /** [alias] tells apart two picked emoji with the same name, like Discord's :name~1: */
    data class Emoji(val emoji: DomainGuildEmoji, val alias: String? = null) : Suggestion {
        override val key get() = "e${emoji.id}"
        override val display get() = ":${alias ?: emoji.name}:"
        override val raw get() = "<${if (emoji.animated) "a" else ""}:${emoji.name}:${emoji.id}>"
    }

    /** A slash command: picking one opens its options instead of inserting text */
    data class Command(val command: DomainCommand) : Suggestion {
        override val key get() = "/${command.applicationId}/${command.name}"
        override val display get() = "/${command.name}"
        override val raw get() = ""
    }
}

/** The word being typed at the end of the input, when it's a mention or emoji trigger */
data class AutocompleteQuery(val trigger: Char, val text: String, val start: Int)

object Autocomplete {
    private val MASS_MENTIONS = listOf("everyone", "here")

    /** @everyone and @here, when what's typed after the @ could be one of them */
    fun massMentions(text: String): List<Suggestion> =
        MASS_MENTIONS.filter { it.startsWith(text, ignoreCase = true) }.map { Suggestion.MassMention(it) }

    /**
     * What's typed after a "/" that starts the message, when it could still be a command
     * name (with subcommands, so spaces are allowed), or null
     */
    fun commandQuery(textBeforeCursor: String): String? {
        if (!textBeforeCursor.startsWith("/")) return null
        val query = textBeforeCursor.substring(1)
        if ('\n' in query || query.length > MAX_COMMAND_QUERY || query.startsWith(" ")) return null
        return query
    }

    private const val MAX_COMMAND_QUERY = 64

    private val TOKEN = Regex("""(?:^|\s)([@#:])([^\s@#:<>]{0,32})$""")

    fun queryAt(text: String): AutocompleteQuery? {
        val match = TOKEN.find(text) ?: return null
        val trigger = match.groupValues[1][0]
        val query = match.groupValues[2]
        // :e is too short to mean an emoji; "time: 5" isn't one either
        if (trigger == ':' && query.length < 2) return null
        return AutocompleteQuery(trigger, query, match.groups[1]!!.range.first)
    }

    /**
     * Puts [suggestion] in place of the word being typed, which ends at [cursor].
     * @return the new text and where the cursor goes
     */
    fun apply(text: String, cursor: Int, query: AutocompleteQuery, suggestion: Suggestion): Pair<String, Int> {
        val inserted = suggestion.display + " "
        val after = text.substring(cursor.coerceIn(0, text.length)).removePrefix(" ")
        return (text.substring(0, query.start) + inserted + after) to (query.start + inserted.length)
    }

    /**
     * Puts [inserted] at [cursor], e.g. an emoji from the picker.
     * @return the new text and where the cursor goes
     */
    fun insert(text: String, cursor: Int, inserted: String): Pair<String, Int> {
        val at = cursor.coerceIn(0, text.length)
        return (text.substring(0, at) + inserted + text.substring(at)) to (at + inserted.length)
    }

    /**
     * Adds [suggestion] to the ones [picked] for this message, keyed by what's shown in the input.
     * An emoji whose :name: is taken by a different one gets an alias (:name~1:), so each is
     * sent as itself.
     * @return the suggestion as added, which may have an alias
     */
    fun register(picked: MutableMap<String, Suggestion>, suggestion: Suggestion): Suggestion {
        var added = suggestion
        if (suggestion is Suggestion.Emoji) {
            var n = 0
            while (picked[added.display].let { it != null && it.key != suggestion.key }) {
                n++
                added = suggestion.copy(alias = "${suggestion.emoji.name}~$n")
            }
        }
        picked[added.display] = added
        return added
    }

    /**
     * Turns what the user sees (@name, #channel, :emoji:) into Discord's syntax for the
     * suggestions they picked. Longer names first, so "@ann" doesn't eat "@anna".
     */
    fun expand(text: String, picked: Collection<Suggestion>): String {
        var result = text
        for (suggestion in picked.sortedByDescending { it.display.length }) {
            val pattern = Regex(Regex.escape(suggestion.display) + """(?=$|[\s.,!?;)\]])""")
            result = pattern.replace(result) { suggestion.raw }
        }
        return result
    }

    /** Best matches first: names starting with the query, then containing it */
    fun <T> rank(items: List<T>, query: String, names: (T) -> List<String>): List<T> {
        if (query.isEmpty()) return items
        val q = query.lowercase()
        fun score(item: T): Int {
            val all = names(item).map { it.lowercase() }
            return when {
                all.any { it == q } -> 0
                all.any { it.startsWith(q) } -> 1
                all.any { it.contains(q) } -> 2
                else -> 3
            }
        }
        return items.map { it to score(it) }.filter { it.second < 3 }.sortedBy { it.second }.map { it.first }
    }
}
