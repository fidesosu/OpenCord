package tools.senko.opencord.ui.screens.home.panels.messagemenu

import tools.senko.opencord.domain.message.DomainMessageRegular
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import tools.senko.opencord.R
import tools.senko.opencord.domain.message.DomainMessage
import tools.senko.opencord.ui.viewmodel.MessageMenuViewModel

/**
 * An entry in a message's long-press menu. The menu is built from [MessageActionRegistry],
 * so features (and later plugins) add entries there instead of editing the menu screen.
 */
@Stable
class MessageAction(
    /** Unique; used to place other actions relative to this one */
    val key: String,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    /** Shown in the error color, for things that can't be undone */
    val destructive: Boolean = false,
    /** Whether the action applies to this message for the current user */
    val isVisible: (MessageActionTarget) -> Boolean = { true },
    val onClick: (MessageActionTarget) -> Unit,
)

/** What a [MessageAction] works on: the message and what the current user may do with it */
@Stable
class MessageActionTarget(
    val message: DomainMessage,
    val canEdit: Boolean,
    val canDelete: Boolean,
    val canPin: Boolean,
    /** A thread can be started on the message (guild text channel, with permission) */
    val canCreateThread: Boolean = false,
    /** Discord's developer mode is on, for actions like "Copy ID" */
    val developerMode: Boolean = false,
    /** The menu's own operations (reply, copy, ...) for the built-in actions */
    internal val menu: MessageMenuViewModel,
)

/** The message menu's actions, in display order */
class MessageActionRegistry {
    private val _actions = mutableStateListOf<MessageAction>()
    val actions: List<MessageAction> get() = _actions

    /** Adds [action] after the action with key [after], or at the end */
    fun register(action: MessageAction, after: String? = null) {
        _actions.removeAll { it.key == action.key }
        val index = after?.let { key -> _actions.indexOfFirst { it.key == key } }?.takeIf { it >= 0 }
        if (index != null) _actions.add(index + 1, action) else _actions.add(action)
    }

    fun unregister(key: String) {
        _actions.removeAll { it.key == key }
    }

    init {
        register(
            MessageAction("reply", R.string.message_action_reply, R.drawable.ic_reply) { it.menu.onReply() }
        )
        register(
            MessageAction(
                key = "forward",
                label = R.string.message_action_forward,
                icon = R.drawable.ic_forward,
                // System messages (joins, pins...) can't be forwarded
                isVisible = { it.message is DomainMessageRegular },
            ) { it.menu.onForward() }
        )
        register(
            MessageAction(
                key = "edit",
                label = R.string.message_action_edit,
                icon = R.drawable.ic_edit,
                isVisible = { it.canEdit },
            ) { it.menu.onEdit() }
        )
        register(
            MessageAction(
                key = "pin",
                label = R.string.message_action_pin,
                icon = R.drawable.ic_pin,
                isVisible = { it.canPin && !it.message.pinned },
            ) { it.menu.togglePinned() }
        )
        register(
            MessageAction(
                key = "unpin",
                label = R.string.message_action_unpin,
                icon = R.drawable.ic_pin,
                isVisible = { it.canPin && it.message.pinned },
            ) { it.menu.togglePinned() }
        )
        register(
            MessageAction(
                key = "create_thread",
                label = R.string.threads_create,
                icon = R.drawable.ic_thread,
                isVisible = { it.canCreateThread },
            ) { it.menu.onCreateThread() }
        )
        register(
            MessageAction("mark_unread", R.string.message_action_mark_unread, R.drawable.ic_mark_unread) { it.menu.onMarkUnread() }
        )
        register(
            MessageAction(
                "copy_text",
                R.string.message_action_copy_text,
                R.drawable.ic_file_copy,
                // A message that's only attachments or embeds has nothing to copy
                isVisible = { it.message.content.isNotBlank() },
            ) { it.menu.onCopyMessage() }
        )
        register(
            MessageAction("copy_link", R.string.message_action_copy_link, R.drawable.ic_link) { it.menu.onCopyLink() }
        )
        register(
            MessageAction(
                key = "copy_id",
                label = R.string.message_action_copy_id,
                icon = R.drawable.ic_file_copy,
                // Like Discord: IDs are for developers, so only with developer mode on
                isVisible = { it.developerMode },
            ) { it.menu.onCopyId() }
        )
        register(
            MessageAction(
                key = "delete",
                label = R.string.message_action_delete,
                icon = R.drawable.ic_delete,
                destructive = true,
                isVisible = { it.canDelete },
            ) { it.menu.onDelete() }
        )
    }
}
