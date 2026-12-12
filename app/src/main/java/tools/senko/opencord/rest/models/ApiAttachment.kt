package tools.senko.opencord.rest.models

import tools.senko.opencord.domain.attachment.DomainAttachment
import tools.senko.opencord.domain.attachment.DomainPictureAttachment
import tools.senko.opencord.domain.attachment.DomainVideoAttachment
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiAttachment(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("filename")
    val filename: String,

    @SerialName("size")
    val size: Int,

    @SerialName("url")
    val url: String,

    @SerialName("proxy_url")
    val proxyUrl: String,

    @SerialName("width")
    val width: Int? = null,

    @SerialName("height")
    val height: Int? = null,

    @SerialName("content_type")
    val contentType: String? = null,

    /** [ATTACHMENT_FLAG_EXPLICIT] and others */
    @SerialName("flags")
    val flags: Int = 0,
)

/** Discord flagged the media as explicit (attachments, embeds and embed media alike) */
const val MEDIA_FLAG_EXPLICIT = 1 shl 4
const val ATTACHMENT_FLAG_EXPLICIT = MEDIA_FLAG_EXPLICIT

fun DomainAttachment.toApi(): ApiAttachment {
    return when (this) {
        is DomainVideoAttachment -> ApiAttachment(
            id = ApiSnowflake(id),
            filename = filename,
            size = size,
            url = url,
            proxyUrl = proxyUrl,
            width = width,
            height = height,
            contentType = type,
            flags = flags,
        )
        is DomainPictureAttachment -> ApiAttachment(
            id = ApiSnowflake(id),
            filename = filename,
            size = size,
            url = url,
            proxyUrl = proxyUrl,
            width = width,
            height = height,
            contentType = type,
            flags = flags,
        )
        else -> ApiAttachment(
            id = ApiSnowflake(id),
            filename = filename,
            size = size,
            url = url,
            proxyUrl = proxyUrl,
            width = null,
            height = null,
            contentType = type,
            flags = flags,
        )
    }
}
