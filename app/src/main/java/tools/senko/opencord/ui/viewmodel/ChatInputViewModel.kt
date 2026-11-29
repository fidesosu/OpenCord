package tools.senko.opencord.ui.viewmodel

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
    persistentDataManager: PersistentDataManager,
) : BasePersistenceViewModel(persistentDataManager) {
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
        if (content.isBlank()) return

        val currentMode = mode
        val channelId = openChannel.value.channelId
        pendingContent = ""
        sendEnabled = false

        viewModelScope.launch {
            try {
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
                        ),
                    )
                    ComposerMode.Normal -> api.postChannelMessage(
                        channelId = channelId,
                        body = MessageBody(content = content),
                    )
                }
                if (currentMode !is ComposerMode.Normal) composer.setMode(ComposerMode.Normal)
            } catch (e: Exception) {
                // Give the text back so it isn't lost
                if (pendingContent.isEmpty()) pendingContent = content
                toasts.showToast(
                    if (currentMode is ComposerMode.Edit) "Couldn't edit the message" else "Couldn't send the message",
                )
            } finally {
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
