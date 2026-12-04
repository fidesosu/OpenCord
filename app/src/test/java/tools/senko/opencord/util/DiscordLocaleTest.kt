package tools.senko.opencord.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class DiscordLocaleTest {
    private fun of(tag: String) = DiscordLocale.fromLocale(Locale.forLanguageTag(tag))

    @Test
    fun `tags Discord has stay as they are`() {
        assertEquals("fi", of("fi"))
        assertEquals("pt-BR", of("pt-BR"))
        assertEquals("en-GB", of("en-GB"))
        assertEquals("zh-CN", of("zh-CN"))
    }

    @Test
    fun `a regional tag falls back to its language`() {
        assertEquals("de", of("de-DE"))
        assertEquals("fi", of("fi-FI"))
        assertEquals("ja", of("ja-JP"))
        assertEquals("sv-SE", of("sv-FI"))
    }

    @Test
    fun `languages Discord splits by region pick the closest`() {
        assertEquals("es-ES", of("es-ES"))
        assertEquals("es-ES", of("es"))
        assertEquals("es-419", of("es-MX"))
        assertEquals("pt-BR", of("pt-PT"))
        assertEquals("en-US", of("en-AU"))
        assertEquals("zh-TW", of("zh-HK"))
        assertEquals("zh-TW", of("zh-Hant"))
        assertEquals("zh-CN", of("zh-SG"))
    }

    @Test
    fun `old and alternative codes map to Discord's`() {
        assertEquals("id", of("in-ID"))
        assertEquals("id", of("id-ID"))
        assertEquals("no", of("nb-NO"))
    }

    @Test
    fun `languages Discord lacks fall back to en-US`() {
        assertEquals("en-US", of("af-ZA"))
        assertEquals("en-US", of("ar-SA"))
    }

    @Test
    fun `checkDiscordLocale keeps valid ones and maps the rest`() {
        assertEquals("pt-BR", DiscordLocale.checkDiscordLocale("pt-BR"))
        assertEquals("de", DiscordLocale.checkDiscordLocale("de-AT"))
    }
}
