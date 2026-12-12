package tools.senko.opencord.rest.models.embed

import tools.senko.opencord.rest.service.DiscordCdnServiceImpl
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiEmbedMedia(
    @SerialName("url")
    val url: String,

    @SerialName("proxy_url")
    val proxyUrl: String? = null,

    @SerialName("height")
    val height: Int? = null,

    @SerialName("width")
    val width: Int? = null,

    @SerialName("flags")
    val flags: Int = 0,
) {
    /** The proxy URL resized for showing in chat, or the raw URL without a proxy */
    val sizedUrl: String by lazy { previewUrl(DiscordCdnServiceImpl.MAX_PREVIEW_SIDE) }

    /** Like [sizedUrl], at most [maxSide] pixels on its longest side (smaller when saving data) */
    fun previewUrl(maxSide: Int): String = when {
        proxyUrl == null -> url
        width != null && height != null ->
            DiscordCdnServiceImpl.getMediaPreviewUrl(proxyUrl, width, height, maxSide)
        else -> proxyUrl
    }

    /** Like [sizedUrl], for a picture shown small: at most [maxSide] pixels on its longest side */
    fun thumbnailUrl(maxSide: Int): String = when {
        proxyUrl == null -> url
        else -> DiscordCdnServiceImpl.getMediaPreviewUrl(proxyUrl, width ?: maxSide, height ?: maxSide, maxSide)
    }

    val aspectRatio: Float
        get() = (width?.toFloat() ?: 1f) / (height?.toFloat() ?: 1f)
}
