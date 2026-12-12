package tools.senko.opencord.domain.usersettings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tools.senko.opencord.rest.models.user.settings.toApi
import tools.senko.opencord.ui.screens.home.panels.currentuser.sheet.ClearAfter
import java.time.ZoneId
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class CustomStatusTest {
    @Test
    fun expiryGoesToDiscordAndBack() {
        val status = DomainCustomStatus(
            text = "cooking",
            expiresAt = Instant.parse("2026-12-11T18:30:00Z"),
            emojiId = null,
            emojiName = "🍳",
        )
        val api = status.toApi()
        assertEquals("2026-12-11T18:30:00Z", api.expiresAt)
        assertEquals(status, api.toDomain())
    }

    @Test
    fun noExpiryStaysNull() {
        val status = DomainCustomStatus(text = "hi", expiresAt = null, emojiId = null, emojiName = null)
        assertNull(status.toApi().expiresAt)
    }

    @Test
    fun clearAfterDurations() {
        val now = Instant.parse("2026-12-11T10:00:00Z")
        assertNull(ClearAfter.Never.expiry(now))
        assertEquals(now + 30.minutes, ClearAfter.HalfHour.expiry(now))
        assertEquals(now + 1.hours, ClearAfter.Hour.expiry(now))
        assertEquals(now + 4.hours, ClearAfter.FourHours.expiry(now))
    }

    @Test
    fun clearTodayIsTheNextLocalMidnight() {
        // 23:00 in Amsterdam (UTC+1 in December) clears an hour later, at local midnight
        val now = Instant.parse("2026-12-11T22:00:00Z")
        val expiry = ClearAfter.Today.expiry(now, ZoneId.of("Europe/Amsterdam"))
        assertEquals(Instant.parse("2026-12-11T23:00:00Z"), expiry)
    }
}
