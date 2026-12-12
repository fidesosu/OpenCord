package tools.senko.opencord.domain.attachment

import androidx.compose.runtime.Immutable
import tools.senko.opencord.db.entity.message.EntityAttachment
import tools.senko.opencord.rest.models.ApiAttachment

@Immutable
interface DomainAttachment {
    val id: Long
    val filename: String
    val size: Int
    val url: String
    val proxyUrl: String
    val type: String?
    /** Discord's attachment flags, e.g. [tools.senko.opencord.rest.models.ATTACHMENT_FLAG_EXPLICIT] */
    val flags: Int

    /** Discord's scan flagged this as explicit media */
    val isExplicit: Boolean
        get() = flags and tools.senko.opencord.rest.models.ATTACHMENT_FLAG_EXPLICIT != 0
}

fun ApiAttachment.toDomain(): DomainAttachment {
    val contentType = contentType ?: guessContentType(filename)
    return when {
        contentType?.startsWith("video/") == true -> DomainVideoAttachment(
            id = id.value,
            filename = filename,
            size = size,
            url = url,
            proxyUrl = proxyUrl,
            width = width ?: 100,
            height = height ?: 100,
            type = contentType,
            flags = flags,
        )
        contentType?.startsWith("image/") == true -> DomainPictureAttachment(
            id = id.value,
            filename = filename,
            size = size,
            url = url,
            proxyUrl = proxyUrl,
            width = width ?: 100,
            height = height ?: 100,
            type = contentType,
            flags = flags,
        )
        else -> DomainFileAttachment(
            id = id.value,
            filename = filename,
            size = size,
            url = url,
            proxyUrl = proxyUrl,
            type = contentType,
            flags = flags,
        )
    }
}

fun EntityAttachment.toDomain(): DomainAttachment {
    val type = contentType?.takeIf { it.isNotEmpty() } ?: guessContentType(fileName)
    return when {
        type?.startsWith("video/") == true -> DomainVideoAttachment(
            id = id,
            filename = fileName,
            size = size,
            url = url,
            proxyUrl = proxyUrl,
            width = width ?: 100,
            height = height ?: 100,
            type = type,
            flags = flags,
        )
        type?.startsWith("image/") == true -> DomainPictureAttachment(
            id = id,
            filename = fileName,
            size = size,
            url = url,
            proxyUrl = proxyUrl,
            width = width ?: 100,
            height = height ?: 100,
            type = type,
            flags = flags,
        )
        else -> DomainFileAttachment(
            id = id,
            filename = fileName,
            size = size,
            url = url,
            proxyUrl = proxyUrl,
            type = type,
            flags = flags,
        )
    }
}

/** Discord leaves out the content type for some uploads; going by the extension then */
private fun guessContentType(filename: String): String? =
    android.webkit.MimeTypeMap.getSingleton()
        .getMimeTypeFromExtension(filename.substringAfterLast('.', "").lowercase())
