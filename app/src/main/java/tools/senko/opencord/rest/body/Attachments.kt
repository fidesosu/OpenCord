package tools.senko.opencord.rest.body

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Asks Discord where to upload files before sending them, like the official clients do:
 * each file gets a signed cloud storage URL, and the message then refers to the uploaded files.
 */
@Serializable
data class AttachmentUploadsBody(
    @SerialName("files")
    val files: List<AttachmentUploadFile>,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class AttachmentUploadFile(
    /** Matches the file to its upload slot in the response */
    @SerialName("id")
    val id: String,

    @SerialName("filename")
    val filename: String,

    @SerialName("file_size")
    val fileSize: Long,

    @EncodeDefault
    @SerialName("is_clip")
    val isClip: Boolean = false,
)

@Serializable
data class AttachmentUploadsResponse(
    @SerialName("attachments")
    val attachments: List<AttachmentUploadSlot>,
)

@Serializable
data class AttachmentUploadSlot(
    /** The [AttachmentUploadFile.id] it's for; Discord sends it back as a number */
    @SerialName("id")
    val id: Long,

    @SerialName("upload_url")
    val uploadUrl: String,

    @SerialName("upload_filename")
    val uploadFilename: String,
)

/** A file uploaded through an [AttachmentUploadSlot], referenced when sending the message */
@Serializable
data class MessageAttachmentBody(
    @SerialName("id")
    val id: String,

    @SerialName("filename")
    val filename: String,

    @SerialName("uploaded_filename")
    val uploadedFilename: String,
)
