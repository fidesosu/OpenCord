package tools.senko.opencord.store

import tools.senko.opencord.domain.message.DomainMessage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Asks the chat to open a channel (and optionally jump to a message) from anywhere: the
 * mentions screen, a profile's "Message" button, the friends list, a link.
 */
class ChatNavigator {
    data class Request(
        /** -1 for DMs */
        val guildId: Long,
        val channelId: Long,
        val messageId: Long? = null,
    )

    private val _pending = MutableStateFlow<Request?>(null)
    val pending: StateFlow<Request?> = _pending.asStateFlow()

    fun open(guildId: Long, channelId: Long, messageId: Long? = null) {
        _pending.value = Request(guildId, channelId, messageId)
    }

    /** A server to show in the drawer (its channel list), e.g. a mutual server in a profile */
    private val _showGuild = MutableStateFlow<Long?>(null)
    val showGuild: StateFlow<Long?> = _showGuild.asStateFlow()

    fun showGuild(guildId: Long) {
        _showGuild.value = guildId
    }

    /** The home screen took the request */
    fun consumeShowGuild(guildId: Long) {
        _showGuild.compareAndSet(guildId, null)
    }

    /** An invite link that was opened, shown in a dialog over the app */
    private val _invite = MutableStateFlow<String?>(null)
    val invite: StateFlow<String?> = _invite.asStateFlow()

    fun showInvite(code: String) {
        _invite.value = code
    }

    fun dismissInvite() {
        _invite.value = null
    }

    /** A message picked to be forwarded, shown in the forward sheet over the app */
    private val _forward = MutableStateFlow<DomainMessage?>(null)
    val forward: StateFlow<DomainMessage?> = _forward.asStateFlow()

    fun forward(message: DomainMessage) {
        _forward.value = message
    }

    fun dismissForward() {
        _forward.value = null
    }

    /** The chat took the request */
    fun consume(request: Request) {
        _pending.compareAndSet(request, null)
    }

    companion object {
        const val DIRECT_MESSAGES = -1L
    }
}
