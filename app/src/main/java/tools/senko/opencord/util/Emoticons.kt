package tools.senko.opencord.util

/**
 * Turns typed emoticons into emoji when a message is sent, like Discord's "Automatically convert
 * emoticons" setting. Only whole words count (":)" alone, not "a:)" or ":)b"), and code (inline and
 * blocks), links and mentions or custom emoji (<...>) are left as they are.
 */
object Emoticons {
    /** A word has to match one of these exactly */
    private val MAP: Map<String, String> = mapOf(
        ":)" to "🙂", // slight_smile
        ":-)" to "🙂",
        "(:" to "🙂",
        ":(" to "😦", // frowning
        ":-(" to "😦",
        "):" to "😦",
        ":D" to "😃", // smiley
        ":-D" to "😃",
        ";)" to "😉", // wink
        ";-)" to "😉",
        ":P" to "😛", // stuck_out_tongue
        ":p" to "😛",
        ":-P" to "😛",
        ":-p" to "😛",
        ":o" to "😮", // open_mouth
        ":O" to "😮",
        ":-o" to "😮",
        ":-O" to "😮",
        ":|" to "😐", // neutral_face
        ":-|" to "😐",
        ":/" to "😕", // confused
        ":-/" to "😕",
        ":'(" to "😢", // cry
        ">:(" to "😠", // angry
        "<3" to "❤️", // heart
        "</3" to "💔", // broken_heart
        "B)" to "😎", // sunglasses
        "8)" to "😎",
    )

    fun convert(text: String): String {
        if (MAP.keys.none { it in text }) return text

        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            // Code blocks and inline code: copied through untouched
            if (text.startsWith("```", i)) {
                val end = text.indexOf("```", i + 3).let { if (it < 0) text.length else it + 3 }
                out.append(text, i, end)
                i = end
                continue
            }
            if (text[i] == '`') {
                val close = text.indexOf('`', i + 1)
                val end = if (close < 0) text.length else close + 1
                out.append(text, i, end)
                i = end
                continue
            }
            if (text[i].isWhitespace()) {
                out.append(text[i])
                i++
                continue
            }

            // A word: up to the next space or code
            var end = i
            while (end < text.length && !text[end].isWhitespace() && text[end] != '`') end++
            val word = text.substring(i, end)
            out.append(MAP[word] ?: word)
            i = end
        }
        return out.toString()
    }
}
