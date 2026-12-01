package tools.senko.opencord.manager

import java.io.File
import androidx.core.content.FileProvider
import android.webkit.MimeTypeMap
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import io.ktor.client.HttpClient
import io.ktor.client.plugins.onUpload
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.jvm.javaio.toByteReadChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tools.senko.opencord.rest.body.AttachmentUploadFile
import tools.senko.opencord.rest.body.MessageAttachmentBody
import tools.senko.opencord.rest.service.DiscordApiService
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

/** A file picked to send with the next message */
@Stable
class PendingAttachment(
    val uri: Uri,
    val filename: String,
    val size: Long,
    val mimeType: String?,
) {
    /** Locally unique, for list keys */
    val key: Long = nextKey.incrementAndGet()

    val isImage get() = mimeType?.startsWith("image/") == true
    val isVideo get() = mimeType?.startsWith("video/") == true

    /** 0..1 while uploading */
    var progress by mutableFloatStateOf(0f)

    private companion object {
        val nextKey = AtomicLong()
    }
}

interface AttachmentUploader {
    /** Reads a picked file's name, size and type; null if it can't be read */
    suspend fun describe(uri: Uri): PendingAttachment?

    /**
     * Copies content another app handed over (a pasted image, one from the keyboard) into
     * the app's cache, since the permission to read it can end before the message is sent.
     * Returns the copy's uri, or null if it can't be read.
     */
    suspend fun keepCopy(uri: Uri): Uri?

    /** Uploads [attachments] for a message in [channelId], returning what to send with it */
    suspend fun upload(channelId: Long, attachments: List<PendingAttachment>): List<MessageAttachmentBody>
}

class AttachmentUploaderImpl(
    private val context: Context,
    private val api: DiscordApiService,
    private val uploadClient: HttpClient,
) : AttachmentUploader {
    override suspend fun describe(uri: Uri): PendingAttachment? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var name: String? = null
        var size: Long? = null
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    name = cursor.getString(0)
                    size = cursor.getLong(1).takeIf { !cursor.isNull(1) }
                }
            }
        PendingAttachment(
            uri = uri,
            filename = name ?: uri.lastPathSegment ?: "file",
            size = size ?: return@withContext null,
            mimeType = resolver.getType(uri),
        )
    }

    override suspend fun keepCopy(uri: Uri): Uri? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val described = describe(uri)
        val extension = resolver.getType(uri)?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        val name = described?.filename?.takeIf { '.' in it }
            ?: "pasted_${System.currentTimeMillis()}${extension?.let { ".$it" }.orEmpty()}"
        val dir = File(context.cacheDir, "received").apply { mkdirs() }
        // Copies from earlier messages are uploaded by now; keep the cache from growing
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > MAX_COPY_AGE_MS }?.forEach { it.delete() }
        val file = File(File(dir, System.nanoTime().toString()).apply { mkdirs() }, name.replace('/', '_'))
        try {
            resolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } } ?: return@withContext null
        } catch (e: Exception) {
            file.delete()
            return@withContext null
        }
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    override suspend fun upload(
        channelId: Long,
        attachments: List<PendingAttachment>,
    ): List<MessageAttachmentBody> {
        val slots = api.requestAttachmentUploads(
            channelId = channelId,
            files = attachments.mapIndexed { i, attachment ->
                AttachmentUploadFile(id = i.toString(), filename = attachment.filename, fileSize = attachment.size)
            },
        )

        return attachments.mapIndexed { i, attachment ->
            val slot = slots.first { it.id == i.toLong() }
            uploadFile(slot.uploadUrl, attachment)
            MessageAttachmentBody(
                id = slot.id.toString(),
                filename = attachment.filename,
                uploadedFilename = slot.uploadFilename,
            )
        }
    }

    private suspend fun uploadFile(url: String, attachment: PendingAttachment) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val response = uploadClient.put(url) {
            // Streamed from the file with a known length, so big files never sit in memory
            setBody(object : OutgoingContent.ReadChannelContent() {
                override val contentLength = attachment.size
                override val contentType = ContentType.Application.OctetStream
                override fun readFrom(): ByteReadChannel {
                    val stream = resolver.openInputStream(attachment.uri)
                        ?: throw IOException("Can't read ${attachment.filename}")
                    return stream.toByteReadChannel()
                }
            })
            onUpload { sent, total ->
                val length = total ?: attachment.size
                if (length > 0) attachment.progress = (sent.toFloat() / length).coerceIn(0f, 1f)
            }
        }
        if (!response.status.isSuccess()) throw IOException("Upload failed: ${response.status}")
        attachment.progress = 1f
    }
}

private const val MAX_COPY_AGE_MS = 24 * 60 * 60 * 1000L
