package tools.senko.opencord.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiscordLinksTest {
    @Test
    fun messageLinks() {
        assertEquals(
            DiscordLink.Channel(1, 2, 3),
            DiscordLinks.parse("https://discord.com/channels/1/2/3"),
        )
        assertEquals(
            DiscordLink.Channel(null, 2, null),
            DiscordLinks.parse("https://ptb.discord.com/channels/@me/2"),
        )
    }

    @Test
    fun invites() {
        assertEquals(DiscordLink.Invite("abc-DEF"), DiscordLinks.parse("https://discord.gg/abc-DEF"))
        assertEquals(DiscordLink.Invite("xyz"), DiscordLinks.parse("https://discord.com/invite/xyz?event=1"))
    }

    @Test
    fun otherLinksAreLeftAlone() {
        assertNull(DiscordLinks.parse("https://example.com/channels/1/2"))
        assertNull(DiscordLinks.parse("https://discord.com/app"))
        assertNull(DiscordLinks.parse("https://discord.com/channels/abc/2"))
        assertNull(DiscordLinks.parse("not a link"))
    }

    @Test
    fun `invite codes are found in message text, once each`() {
        val text = "join https://discord.gg/abc123, or (https://discord.com/invite/xyz-9)! " +
            "again https://discord.gg/abc123 and https://discord.com/channels/1/2 and https://example.com/invite/no"
        assertEquals(listOf("abc123", "xyz-9"), DiscordLinks.inviteCodes(text))
        assertEquals(emptyList<String>(), DiscordLinks.inviteCodes("discord.gg/abc without a scheme"))
    }
}
