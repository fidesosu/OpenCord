package tools.senko.opencord.ui.viewmodel

import tools.senko.opencord.util.Logger
import tools.senko.opencord.manager.PendingAttachment
import tools.senko.opencord.manager.AttachmentUploader
import tools.senko.opencord.R
import androidx.compose.runtime.mutableStateListOf
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import tools.senko.opencord.manager.PersistentDataManager
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.rest.body.AllowedMentionsBody
import tools.senko.opencord.rest.body.MessageBody
import tools.senko.opencord.rest.body.MessageReferenceBody
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.store.ComposerMode
import tools.senko.opencord.store.ComposerStore
import tools.senko.opencord.ui.viewmodel.base.BasePersistenceViewModel
import tools.senko.opencord.util.collectIn
import tools.senko.opencord.util.throttle

@Stable
class ChatInputViewModel(
    private val api: DiscordApiService,
    private val composer: ComposerStore,
    private val toasts: ToastManager,
    private val uploader: AttachmentUploader,
    private val logger: Logger,
    persistentDataManager: PersistentDataManager,
) : BasePersistenceViewModel(persistentDataManager) {
    /** Files to send with the next message */
    val attachments = mutableStateListOf<PendingAttachment>()

    /** Whether the message (and its files) is being sent; files show their progress */
    var uploading by mutableStateOf(false)
        private set

    val canSend: Boolean
        get() = sendEnabled && (pendingContent.isNotBlank() || (attachments.isNotEmpty() && mode !is ComposerMode.Edit))

    fun addAttachments(uris: List<Uri>) {
        viewModelScope.launch {
            val room = MAX_ATTACHMENTS - attachments.size
            if (uris.size > room) toasts.showToast(R.string.composer_too_many_files, MAX_ATTACHMENTS)
            for (uri in uris.take(room.coerceAtLeast(0))) {
                uploader.describe(uri)?.let { attachments.add(it) }
            }
        }
    }

    fun removeAttachment(attachment: PendingAttachment) {
        if (!uploading) attachments.remove(attachment)
    }

    var sendEnabled by mutableStateOf(true)
        private set
    var pendingContent by mutableStateOf("", neverEqualPolicy())
        private set

    /** Replying to or editing a message, shown above the input */
    var mode by mutableStateOf<ComposerMode>(ComposerMode.Normal)
        private set

    /** The draft from before an edit started, put back when the edit ends */
    private var draftBeforeEdit: String? = null

    fun setPendingMessage(content: String) {
        pendingContent = content
        if (mode !is ComposerMode.Edit) startTyping()
    }

    fun cancelMode() {
        composer.setMode(ComposerMode.Normal)
    }

    fun toggleReplyMention() {
        val reply = mode as? ComposerMode.Reply ?: return
        composer.setMode(reply.copy(mention = !reply.mention))
    }

    fun sendMessage() {
        val content = pendingContent
        val currentMode = mode
        val files = if (currentMode is ComposerMode.Edit) emptyList() else attachments.toList()
        if (content.isBlank() && files.isEmpty()) return

        val channelId = openChannel.value.channelId
        pendingContent = ""
        sendEnabled = false

        viewModelScope.launch {
            try {
                val uploaded = if (files.isNotEmpty()) {
                    uploading = true
                    try {
                        uploader.upload(channelId, files)
                    } catch (e: Exception) {
                        files.forEach { it.progress = 0f }
                        throw UploadFailed(e)
                    }
                } else null

                when (currentMode) {
                    is ComposerMode.Edit -> api.editChannelMessage(
                        channelId = currentMode.message.channelId,
                        messageId = currentMode.message.id,
                        content = content,
                    )
                    is ComposerMode.Reply -> api.postChannelMessage(
                        channelId = channelId,
                        body = MessageBody(
                            content = content,
                            messageReference = MessageReferenceBody(
                                channelId = currentMode.message.channelId.toString(),
                                messageId = currentMode.message.id.toString(),
                                guildId = currentMode.message.guildId?.toString(),
                            ),
                            allowedMentions = AllowedMentionsBody(repliedUser = currentMode.mention),
                            attachments = uploaded,
                        ),
                    )
                    ComposerMode.Normal -> api.postChannelMessage(
                        channelId = channelId,
                        body = MessageBody(content = content, attachments = uploaded),
                    )
                }
                attachments.removeAll(files)
                if (currentMode !is ComposerMode.Normal) composer.setMode(ComposerMode.Normal)
            } catch (e: Exception) {
                logger.warn("ChatInput", "Failed to send", e)
                // Give the text back so it isn't lost; the files stay picked
                if (pendingContent.isEmpty()) pendingContent = content
                toasts.showToast(
                    when {
                        e is UploadFailed -> R.string.composer_error_upload
                        currentMode is ComposerMode.Edit -> R.string.composer_error_edit
                        else -> R.string.composer_error_send
                    },
                )
            } finally {
                uploading = false
                sendEnabled = true
            }
        }
    }

    private val startTyping = throttle(9500, viewModelScope) {
        runCatching { api.startTyping(openChannel.value.channelId) }
    }

    init {
        composer.mode.collectIn(viewModelScope) { newMode ->
            val oldMode = mode
            mode = newMode

            when {
                newMode is ComposerMode.Edit -> {
                    if (oldMode !is ComposerMode.Edit) draftBeforeEdit = pendingContent
                    pendingContent = newMode.message.content
                }
                oldMode is ComposerMode.Edit -> {
                    pendingContent = draftBeforeEdit.orEmpty()
                    draftBeforeEdit = null
                }
            }
        }
    }
}

private class UploadFailed(cause: Throwable) : Exception(cause)

/** Discord's limit on files per message */
private const val MAX_ATTACHMENTS = 10
