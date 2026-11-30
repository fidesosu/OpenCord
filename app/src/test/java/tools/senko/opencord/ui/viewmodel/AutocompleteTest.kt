package tools.senko.opencord.ui.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tools.senko.opencord.domain.channel.DomainTextChannel
import tools.senko.opencord.domain.emoji.DomainGuildEmoji

class AutocompleteTest {
    private val general = Suggestion.Channel(DomainTextChannel(9, 1, "general", 0, null, false))
    private val emoji = Suggestion.Emoji(DomainGuildEmoji(5, "blobwave", animated = false))

    @Test
    fun findsTheWordBeingTyped() {
        assertEquals(AutocompleteQuery('@', "se", 3), Autocomplete.queryAt("hi @se"))
        assertEquals(AutocompleteQuery('#', "", 0), Autocomplete.queryAt("#"))
        assertEquals(AutocompleteQuery(':', "bl", 0), Autocomplete.queryAt(":bl"))
    }

    @Test
    fun ignoresWhatIsNotATrigger() {
        assertNull(Autocomplete.queryAt("mail@example"))
        assertNull(Autocomplete.queryAt("time: 5"))
        assertNull(Autocomplete.queryAt(":b"))
        assertNull(Autocomplete.queryAt("@done "))
    }

    @Test
    fun applyReplacesTheWordAndKeepsTheRest() {
        val query = Autocomplete.queryAt("see #ge")!!
        val (text, cursor) = Autocomplete.apply("see #ge later", 7, query, general)
        assertEquals("see #general later", text)
        assertEquals(13, cursor)
    }

    @Test
    fun expandTurnsPickedNamesIntoSyntax() {
        val text = "go to #general, wave :blobwave:"
        assertEquals("go to <#9>, wave <:blobwave:5>", Autocomplete.expand(text, listOf(general, emoji)))
    }

    @Test
    fun expandLeavesLongerNamesAlone() {
        assertEquals("#generalchat", Autocomplete.expand("#generalchat", listOf(general)))
    }

    @Test
    fun rankPutsPrefixMatchesFirst() {
        val names = listOf("bigsenko", "senko", "sen")
        assertEquals(listOf("sen", "senko", "bigsenko"), Autocomplete.rank(names, "sen") { listOf(it) })
    }
}
