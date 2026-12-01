package tools.senko.opencord.manager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji

class FrecencyTest {
    private val day = 24 * 60 * 60 * 1000L

    @Test
    fun usedMoreRanksHigher() {
        var entries = emptyList<Frecency.Entry>()
        entries = Frecency.record(entries, "u:a", 0)
        entries = Frecency.record(entries, "u:b", 0)
        entries = Frecency.record(entries, "u:b", 0)
        assertEquals(listOf("u:b", "u:a"), Frecency.ranked(entries, 0))
    }

    @Test
    fun oldUsesFadeBehindRecentOnes() {
        var entries = emptyList<Frecency.Entry>()
        repeat(3) { entries = Frecency.record(entries, "u:old", 0) }
        // Three uses a month ago are worth less than one today
        entries = Frecency.record(entries, "u:new", 30 * day)
        assertEquals(listOf("u:new", "u:old"), Frecency.ranked(entries, 30 * day))
    }

    @Test
    fun keepsAtMostTheLimit() {
        var entries = emptyList<Frecency.Entry>()
        repeat(Frecency.MAX_ENTRIES + 10) { entries = Frecency.record(entries, "u:$it", it.toLong()) }
        assertEquals(Frecency.MAX_ENTRIES, entries.size)
        assertTrue(entries.any { it.key == "u:${Frecency.MAX_ENTRIES + 9}" })
    }

    @Test
    fun keysAndStorageRoundTrip() {
        val custom = DomainGuildEmoji(42, "blob:wave", animated = true)
        assertEquals(custom, Frecency.emojiOf(Frecency.keyOf(custom)!!))
        assertEquals(DomainUnicodeEmoji("👍🏽"), Frecency.emojiOf(Frecency.keyOf(DomainUnicodeEmoji("👍🏽"))!!))

        val entries = Frecency.record(emptyList(), "u:x", 5)
        assertEquals(entries, Frecency.decode(Frecency.encode(entries)))
    }
}
