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
) {
    /** The proxy URL resized for showing in chat, or the raw URL without a proxy */
    val sizedUrl: String by lazy {
        when {
            proxyUrl == null -> url
            width != null && height != null ->
                DiscordCdnServiceImpl.getMediaPreviewUrl(proxyUrl, width, height)
            else -> proxyUrl
        }
    }

    val aspectRatio: Float
        get() = (width?.toFloat() ?: 1f) / (height?.toFloat() ?: 1f)
}
