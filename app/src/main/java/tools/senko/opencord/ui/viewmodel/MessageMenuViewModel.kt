package tools.senko.opencord.ui.viewmodel

import tools.senko.opencord.store.ComposerStore

import tools.senko.opencord.store.ComposerMode

import kotlinx.coroutines.NonCancellable

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji
import tools.senko.opencord.domain.message.DomainMessage
import tools.senko.opencord.domain.message.url
import tools.senko.opencord.manager.ClipboardManager
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.store.CurrentUserStore
import tools.senko.opencord.store.MessageStore
import tools.senko.opencord.store.fold
import tools.senko.opencord.util.collectIn
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

@Stable
class MessageMenuViewModel(
    messageId: Long,
    private val messages: MessageStore,
    private val currentUserStore: CurrentUserStore,
    private val api: DiscordApiService,
    private val clipboard: ClipboardManager,
    private val toasts: ToastManager,
    private val composer: ComposerStore,
) : ViewModel() {
    sealed interface State {
        object Loading : State
        object Loaded : State
        object Closing : State
    }

    sealed interface PinState {
        object Pinnable : PinState
        object Unpinnable : PinState
        object None : PinState
    }

    var state by mutableStateOf<State>(State.Loading)
        private set

    var message by mutableStateOf<DomainMessage?>(null)
        private set
    var isEditable by mutableStateOf(false)
        private set
    var isDeletable by mutableStateOf(false)
        private set
    var pinState by mutableStateOf<PinState>(PinState.None)
        private set

    val frequentReactions = mutableListOf<DomainEmoji>()

    fun onReply() {
        composer.setMode(ComposerMode.Reply(message ?: return))
        state = State.Closing
    }

    fun onEdit() {
        if (!isEditable) return
        composer.setMode(ComposerMode.Edit(message ?: return))
        state = State.Closing
    }

    fun onReact(emoji: DomainEmoji) {
        val msg = message ?: return
        state = State.Closing
        runAction("Couldn't add the reaction") {
            api.addMeReaction(msg.channelId, msg.id, emoji)
        }
    }

    fun onDelete() {
        if (!isDeletable) return
        val msg = message ?: return

        runAction("Couldn't delete the message") {
            api.deleteChannelMessage(
                channelId = msg.channelId,
                messageId = msg.id,
            )
        }
    }

    /** Runs an API call for a menu action, telling the user when it fails */
    private fun runAction(failureMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch(NonCancellable) {
            try {
                block()
            } catch (e: Exception) {
                toasts.showToast(failureMessage)
            }
        }
    }

    fun onCopyLink() {
        clipboard.setLink(message?.url ?: return)
        toasts.showToast("Copied message link!")
    }

    fun onCopyMessage() {
        clipboard.setText(message?.content ?: return)
        toasts.showToast("Copied message!")
    }

    fun togglePinned() {
        val msg = message ?: return
        val pin = pinState == PinState.Pinnable
        state = State.Closing
        runAction(if (pin) "Couldn't pin the message" else "Couldn't unpin the message") {
            if (pin) api.pinMessage(msg.channelId, msg.id) else api.unpinMessage(msg.channelId, msg.id)
            toasts.showToast(if (pin) "Pinned message" else "Unpinned message")
        }
    }

    fun onCopyId() {
        val id = message?.id ?: return
        clipboard.setText(id.toString())
        toasts.showToast("Copied message ID!")
    }

    init {
        viewModelScope.launch {
            // replay or wait for gw to connect
            val currentUser = currentUserStore.observeCurrentUser().firstOrNull()
            val message = messages.getMessage(messageId)

            if (message == null || currentUser == null) {
                state = State.Closing
                return@launch
            }

            // TODO: frequent emojis
            val emojis = arrayOf(
                "\uD83D\uDDFF",
                "\uD83D\uDC80",
                "\uD83D\uDE2D",
                "\uD83D\uDE15",
                "\uD83D\uDE44",
                "⭐",
            )
            frequentReactions.addAll(
                emojis.map {
                    DomainUnicodeEmoji(it)
                },
            )

            // TODO: message permissions; until then, Discord refuses what isn't allowed
            pinState = if (message.pinned) PinState.Unpinnable else PinState.Pinnable
            isDeletable = currentUser.id == message.author.id
            isEditable = currentUser.id == message.author.id
            this@MessageMenuViewModel.message = message
            state = State.Loaded
        }

        messages.observeMessage(messageId).collectIn(viewModelScope) { event ->
            event.fold(
                onAdd = {},
                onUpdate = { message = it },
                onDelete = { state = State.Closing },
            )
        }

        currentUserStore.observeCurrentUser().collectIn(viewModelScope) { user ->
            if (message == null) return@collectIn

            isDeletable = user.id == message?.author?.id
            isEditable = user.id == message?.author?.id
        }
    }
}
