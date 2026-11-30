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
        )
        else -> DomainFileAttachment(
            id = id.value,
            filename = filename,
            size = size,
            url = url,
            proxyUrl = proxyUrl,
            type = contentType,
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
        )
        else -> DomainFileAttachment(
            id = id,
            filename = fileName,
            size = size,
            url = url,
            proxyUrl = proxyUrl,
            type = type,
        )
    }
}

/** Discord leaves out the content type for some uploads; going by the extension then */
private fun guessContentType(filename: String): String? =
    android.webkit.MimeTypeMap.getSingleton()
        .getMimeTypeFromExtension(filename.substringAfterLast('.', "").lowercase())
