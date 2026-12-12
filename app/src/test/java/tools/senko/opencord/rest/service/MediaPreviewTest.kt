package tools.senko.opencord.rest.service

import org.junit.Assert.assertEquals
import org.junit.Test
import tools.senko.opencord.rest.models.embed.ApiEmbedMedia

class MediaPreviewTest {
    @Test
    fun smallThumbnailsAskForASmallCopy() {
        val media = ApiEmbedMedia(
            url = "https://example.com/a.png",
            proxyUrl = "https://media.discordapp.net/external/abc/a.png",
            width = 1600,
            height = 800,
        )
        assertEquals("https://media.discordapp.net/external/abc/a.png?width=160&height=80", media.thumbnailUrl(160))
    }

    @Test
    fun noProxyMeansTheOriginal() {
        val media = ApiEmbedMedia(url = "https://example.com/a.png")
        assertEquals("https://example.com/a.png", media.thumbnailUrl(160))
    }

    @Test
    fun smallerThanTheLimitStaysAsIs() {
        assertEquals(100 to 50, DiscordCdnServiceImpl.previewSize(100, 50, maxSide = 160))
    }
}
