package tools.senko.opencord.ui.viewmodel

import androidx.compose.runtime.derivedStateOf
import tools.senko.opencord.ui.screens.home.panels.messagemenu.MessageActionTarget
import tools.senko.opencord.ui.screens.home.panels.messagemenu.MessageActionRegistry
import tools.senko.opencord.domain.permissions.DomainPermission
import tools.senko.opencord.store.can
import tools.senko.opencord.store.PermissionStore
import androidx.annotation.StringRes
import tools.senko.opencord.R
import tools.senko.opencord.store.ComposerStore
import tools.senko.opencord.store.ChannelStore
import tools.senko.opencord.domain.message.DomainMessageRegular
import tools.senko.opencord.domain.channel.DomainTextChannel
import tools.senko.opencord.domain.channel.DomainAnnouncementChannel

import tools.senko.opencord.store.ComposerMode

import kotlinx.coroutines.NonCancellable

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.emoji.EmojiRules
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
import tools.senko.opencord.manager.QuickReactionMode

@Stable
class MessageMenuViewModel(
    messageId: Long,
    private val messages: MessageStore,
    private val currentUserStore: CurrentUserStore,
    private val api: DiscordApiService,
    private val clipboard: ClipboardManager,
    private val toasts: ToastManager,
    private val composer: ComposerStore,
    private val permissions: PermissionStore,
    private val channels: ChannelStore,
    private val unreads: tools.senko.opencord.store.UnreadStore,
    private val emojiStore: tools.senko.opencord.store.EmojiStore,
    private val frecency: tools.senko.opencord.manager.EmojiFrecency,
    val actionRegistry: MessageActionRegistry,
    private val navigator: tools.senko.opencord.store.ChatNavigator,
    private val behaviourPrefs: tools.senko.opencord.manager.BehaviourPrefs,
    private val userSettingsStore: tools.senko.opencord.store.UserSettingsStore,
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
    var canCreateThread by mutableStateOf(false)
        private set

    /** Add Reactions: without it the quick reactions and the picker are hidden (existing ones can still be tapped in the chat) */
    var canReact by mutableStateOf(true)
        private set

    /** Use External Emojis: other servers' emoji in this channel */
    var canUseExternalEmoji by mutableStateOf(true)
        private set

    /** Discord's developer mode: only then is "Copy ID" offered */
    var developerMode by mutableStateOf(false)
        private set

    /** Set when the user picked "Create thread"; the chat asks for a name, then creates it */
    var threadRequested by mutableStateOf(false)
        private set

    /** What the menu's actions work on, once loaded */
    val target: MessageActionTarget? by derivedStateOf {
        val message = message ?: return@derivedStateOf null
        MessageActionTarget(
            message = message,
            canEdit = isEditable,
            canDelete = isDeletable,
            canPin = pinState != PinState.None,
            canCreateThread = canCreateThread,
            developerMode = developerMode,
            menu = this,
        )
    }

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

    /**
     * The quick reactions that can be used on this message: the ones picked in the settings, or
     * the most used emoji (also when none were picked)
     */
    private fun quickReactions(guildId: Long?): List<DomainEmoji> {
        val all = emojiStore.emojis.value
        val nitro = currentUserStore.hasNitro
        val usable = { emoji: DomainEmoji ->
            if (emoji !is DomainGuildEmoji) {
                true
            } else {
                val from = all.entries.firstOrNull { (_, list) -> list.any { it.id == emoji.id } }?.key
                EmojiRules.canUse(emoji, from, guildId, nitro, canUseExternalEmoji)
            }
        }
        val settings = behaviourPrefs.settings.value
        val custom = settings.customQuickReactions.filterNotNull()
        val source = if (settings.quickReactionMode == QuickReactionMode.Custom && custom.isNotEmpty()) {
            custom
        } else {
            frecency.frequent.value
        }
        return source.filter(usable).take(QUICK_REACTIONS)
    }

    fun onReact(emoji: DomainEmoji) {
        frecency.record(emoji)
        val msg = message ?: return
        state = State.Closing
        runAction(R.string.message_error_react) {
            api.addMeReaction(msg.channelId, msg.id, emoji)
        }
    }

    fun onDelete() {
        if (!isDeletable) return
        val msg = message ?: return

        runAction(R.string.message_error_delete) {
            api.deleteChannelMessage(
                channelId = msg.channelId,
                messageId = msg.id,
            )
        }
    }

    /** Runs an API call for a menu action, telling the user when it fails */
    private fun runAction(@StringRes failureMessage: Int, block: suspend () -> Unit) {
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
        toasts.showToast(R.string.message_toast_copied_link)
        state = State.Closing
    }

    fun onCopyMessage() {
        clipboard.setText(message?.content ?: return)
        toasts.showToast(R.string.message_toast_copied_text)
        state = State.Closing
    }

    fun togglePinned() {
        val msg = message ?: return
        val pin = pinState == PinState.Pinnable
        state = State.Closing
        runAction(if (pin) R.string.message_error_pin else R.string.message_error_unpin) {
            if (pin) api.pinMessage(msg.channelId, msg.id) else api.unpinMessage(msg.channelId, msg.id)
            toasts.showToast(if (pin) R.string.message_toast_pinned else R.string.message_toast_unpinned)
        }
    }

    fun onMarkUnread() {
        val msg = message ?: return
        state = State.Closing
        runAction(R.string.message_error_mark_unread) {
            unreads.markUnread(msg.channelId, msg.id)
        }
    }

    fun onForward() {
        navigator.forward(message ?: return)
        state = State.Closing
    }

    fun onCreateThread() {
        threadRequested = true
        state = State.Closing
    }

    fun onCopyId() {
        val id = message?.id ?: return
        clipboard.setText(id.toString())
        toasts.showToast(R.string.message_toast_copied_id)
        state = State.Closing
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

            developerMode = userSettingsStore.getUserSettings()?.developerMode ?: false
            val own = currentUser.id == message.author.id
            val isDm = message.guildId == null && permissions.guildOf(message.channelId) == null
            canReact = isDm || permissions.can(message.channelId, DomainPermission.ADD_REACTIONS)
            canUseExternalEmoji = isDm || permissions.can(message.channelId, DomainPermission.USE_EXTERNAL_EMOJIS)
            frequentReactions.addAll(quickReactions(message.guildId))
            val canManage = !isDm && permissions.can(message.channelId, DomainPermission.MANAGE_MESSAGES)
            val canPin = isDm || canManage ||
                (permissions.channelPermissions(message.channelId) ?: 0L) and PIN_MESSAGES != 0L

            pinState = when {
                !canPin -> PinState.None
                message.pinned -> PinState.Unpinnable
                else -> PinState.Pinnable
            }
            isDeletable = own || canManage
            isEditable = own && message is DomainMessageRegular
            val channel = channels.fetchChannel(message.channelId)
            canCreateThread = message is DomainMessageRegular && !isDm &&
                (channel is DomainTextChannel || channel is DomainAnnouncementChannel) &&
                permissions.can(message.channelId, DomainPermission.CREATE_PUBLIC_THREADS)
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

            val own = user.id == message?.author?.id
            isDeletable = own || isDeletable
            isEditable = own && message is DomainMessageRegular
        }
    }
}

/** Newer permission for pinning without Manage Messages; not in [DomainPermission] yet */
private const val PIN_MESSAGES = 1L shl 51

private const val QUICK_REACTIONS = 6
