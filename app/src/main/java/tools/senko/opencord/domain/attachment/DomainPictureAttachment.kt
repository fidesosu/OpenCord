package tools.senko.opencord.domain.attachment

import androidx.compose.runtime.Immutable
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl

@Immutable
data class DomainPictureAttachment(
    override val id: Long,
    override val filename: String,
    override val size: Int,
    override val url: String,
    override val proxyUrl: String,
    override val type: String,
    val width: Int,
    val height: Int,
    override val flags: Int = 0,
) : DomainAttachment {
    /** Resized by the media proxy for showing in a message; the media viewer uses [url] */
    val previewUrl: String
        get() = DiscordCdnServiceImpl.getMediaPreviewUrl(proxyUrl, width, height)

    /** Like [previewUrl], at most [maxSide] pixels on its longest side (smaller when saving data) */
    fun previewUrl(maxSide: Int): String = DiscordCdnServiceImpl.getMediaPreviewUrl(proxyUrl, width, height, maxSide)
}
