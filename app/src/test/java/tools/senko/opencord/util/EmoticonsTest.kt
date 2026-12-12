package tools.senko.opencord.util

import org.junit.Assert.assertEquals
import org.junit.Test

class EmoticonsTest {
    private val smile = "🙂"
    private val heart = "❤️"

    @Test
    fun `whole words are converted`() {
        assertEquals("hi $smile", Emoticons.convert("hi :)"))
        assertEquals("$heart you", Emoticons.convert("<3 you"))
        assertEquals("a\n$smile\tb", Emoticons.convert("a\n:)\tb"))
    }

    @Test
    fun `parts of words are not`() {
        assertEquals("a:) :)b", Emoticons.convert("a:) :)b"))
        assertEquals("https://example.com/:)", Emoticons.convert("https://example.com/:)"))
        assertEquals("<@123> <:name:456>", Emoticons.convert("<@123> <:name:456>"))
    }

    @Test
    fun `code is left alone`() {
        assertEquals("`:)` $smile", Emoticons.convert("`:)` :)"))
        assertEquals("```\n:) <3\n``` $heart", Emoticons.convert("```\n:) <3\n``` <3"))
        assertEquals("`unclosed :)", Emoticons.convert("`unclosed :)"))
    }

    @Test
    fun `text without emoticons is unchanged`() {
        val text = "nothing to see here: really"
        assertEquals(text, Emoticons.convert(text))
    }
}
