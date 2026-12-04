package tools.senko.opencord.domain.emoji

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiRulesTest {
    private val here = 1L
    private val other = 2L
    private val still = DomainGuildEmoji(5, "wave", animated = false)
    private val animated = DomainGuildEmoji(6, "spin", animated = true)

    private fun canUse(
        emoji: DomainGuildEmoji = still,
        from: Long? = here,
        guildId: Long? = here,
        nitro: Boolean = false,
        external: Boolean = true,
    ) = EmojiRules.canUse(emoji, from, guildId, nitro, external)

    @Test
    fun `the server's own still emoji work without Nitro`() {
        assertTrue(canUse())
        // Use External Emojis is about other servers' emoji only
        assertTrue(canUse(external = false))
    }

    @Test
    fun `animated emoji need Nitro`() {
        assertFalse(canUse(emoji = animated))
        assertTrue(canUse(emoji = animated, nitro = true))
    }

    @Test
    fun `other servers' emoji need Nitro and Use External Emojis`() {
        assertFalse(canUse(from = other))
        assertTrue(canUse(from = other, nitro = true))
        assertFalse(canUse(from = other, nitro = true, external = false))
    }

    @Test
    fun `in DMs every server's emoji is external, and only Nitro counts`() {
        assertFalse(canUse(guildId = null))
        assertTrue(canUse(guildId = null, nitro = true, external = false))
    }

    @Test
    fun `emoji from servers the user isn't in can't be used`() {
        assertFalse(canUse(from = null, nitro = true))
    }
}
