package tools.senko.opencord.ast

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tools.senko.opencord.ast.node.SPOILER_TAG
import tools.senko.opencord.di.createMessageParser
import tools.senko.opencord.util.MentionNames
import tools.senko.opencord.util.MessageRenderContext
import tools.senko.simpleast.render

class MarkdownParserTest {
    private val parser = createMessageParser()

    private fun render(text: String, context: Any? = null): AnnotatedString =
        render(nodes = parser.parse(text, null), renderContext = context).toAnnotatedString()

    @Test
    fun plainTextIsUnchanged() {
        assertEquals("hello there, how are you?", render("hello there, how are you?").text)
    }

    @Test
    fun boldIsStyled() {
        val result = render("a **bold** word")
        assertEquals("a bold word", result.text)
        assertTrue(result.spanStyles.any { it.item.fontWeight == FontWeight.Bold && result.text.substring(it.start, it.end) == "bold" })
    }

    @Test
    fun headingsLoseTheirMarkers() {
        assertEquals("Title\nbody", render("# Title\nbody").text)
        assertEquals("Smaller", render("### Smaller").text)
    }

    @Test
    fun hashInsideALineIsNotAHeading() {
        assertEquals("issue # 4", render("issue # 4").text)
    }

    @Test
    fun subtext() {
        assertEquals("small", render("-# small").text)
    }

    @Test
    fun listItemsGetBullets() {
        assertEquals("•  one\n•  two", render("- one\n- two").text)
        assertEquals("1. first", render("1. first").text)
    }

    @Test
    fun italicIsNotAList() {
        assertEquals("italic", render("*italic*").text)
    }

    @Test
    fun quotes() {
        assertEquals("▎ quoted\nnot quoted", render("> quoted\nnot quoted").text)
    }

    @Test
    fun userMentionUsesTheName() {
        val context = MessageRenderContext(mapOf(42L to "Senko"))
        assertEquals("hi @Senko!", render("hi <@42>!", context).text)
        assertEquals("@unknown-user", render("<@7>").text)
    }

    @Test
    fun everyoneMention() {
        assertEquals("@everyone look", render("@everyone look").text)
    }

    @Test
    fun roleAndChannelMentionsUseNames() {
        MentionNames.putRole(5, "Mods", 0x00FF00)
        MentionNames.putChannel(9, "general")
        assertEquals("@Mods in #general", render("<@&5> in <#9>").text)
    }

    @Test
    fun slashCommandMention() {
        assertEquals("use /ban user", render("use </ban user:123456>").text)
    }

    @Test
    fun spoilersAreMarked() {
        val result = render("a ||secret|| b")
        assertEquals("a secret b", result.text)
        val spoiler = result.getStringAnnotations(SPOILER_TAG, 0, result.length).single()
        assertEquals("secret", result.text.substring(spoiler.start, spoiler.end))
    }

    @Test
    fun codeBlockKeepsMarkdownAsIs() {
        assertEquals("**not bold**\n", render("```\n**not bold**\n```").text)
    }
}
