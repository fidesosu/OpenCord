package tools.senko.opencord.ui.viewmodel

import tools.senko.opencord.store.PresenceStore
import tools.senko.opencord.store.DomainPresence
import tools.senko.opencord.domain.channel.DomainUnreadState
import tools.senko.opencord.store.UnreadRules
import tools.senko.opencord.store.UnreadStore
import tools.senko.opencord.store.GuildSettingsStore
import tools.senko.opencord.notifications.GuildNotificationSettings
import tools.senko.opencord.notifications.NotificationRules
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import tools.senko.opencord.domain.channel.DomainPrivateChannel
import tools.senko.opencord.manager.PersistentDataManager
import tools.senko.opencord.store.PrivateChannelStore
import tools.senko.opencord.ui.viewmodel.base.BasePersistenceViewModel
import tools.senko.opencord.util.collectIn
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.R
import kotlinx.coroutines.launch

@Stable
class DirectMessagesViewModel(
    privateChannelStore: PrivateChannelStore,
    persistentDataManager: PersistentDataManager,
    private val unreadStore: UnreadStore,
    presenceStore: PresenceStore,
    guildSettingsStore: GuildSettingsStore,
    private val api: DiscordApiService,
    private val toasts: ToastManager,
) : BasePersistenceViewModel(persistentDataManager) {
    fun markRead(channel: DomainPrivateChannel) {
        val newest = channel.lastMessageId ?: return
        viewModelScope.launch { unreadStore.ack(channel.id, newest) }
    }

    /** Closes a DM or leaves a group; it leaves the list through CHANNEL_DELETE */
    fun close(channel: DomainPrivateChannel) {
        viewModelScope.launch {
            try {
                api.closeDm(channel.id)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                toasts.showToast(R.string.dm_close_failed)
            }
        }
    }

    /** The DMs' notification settings (key 0), for muted conversations */
    private var dmSettings by mutableStateOf<GuildNotificationSettings?>(null)

    private fun isMuted(channel: DomainPrivateChannel) =
        NotificationRules.isMuted(dmSettings, listOf(channel.id), System.currentTimeMillis())

    var presences by mutableStateOf<Map<Long, DomainPresence>>(emptyMap())
        private set

    /** The other person's presence, for one-to-one DMs */
    fun presenceOf(channel: DomainPrivateChannel): DomainPresence? =
        if (channel.isGroup) null else channel.recipients.firstOrNull()?.let { presences[it.id] }

    /** Each DM's read state, for its unread look and message count */
    var readStates by mutableStateOf<Map<Long, DomainUnreadState>>(emptyMap())
        private set

    // Muted conversations stay in the list, without looking unread or showing a count
    fun isUnread(channel: DomainPrivateChannel) =
        !isMuted(channel) && UnreadRules.isUnread(channel.lastMessageId, readStates[channel.id])

    fun mentionCount(channel: DomainPrivateChannel) =
        if (isMuted(channel)) 0 else readStates[channel.id]?.mentionCount ?: 0

    var channels by mutableStateOf(privateChannelStore.channels.value)
        private set

    /** False until the gateway sent the DMs; the list shows placeholders meanwhile */
    var loaded by mutableStateOf(privateChannelStore.loaded.value)
        private set

    /** The open DM, if the open channel is one */
    var selectedChannelId by mutableStateOf(0L)
        private set

    fun selectChannel(channelId: Long) {
        setOpenChannel(GuildsViewModel.DIRECT_MESSAGES_ID, channelId)
    }

    init {
        openChannel.collectIn(viewModelScope) { open ->
            selectedChannelId = if (open.guildId == GuildsViewModel.DIRECT_MESSAGES_ID) open.channelId else 0L
        }

        privateChannelStore.channels.collectIn(viewModelScope) {
            channels = it
        }
        privateChannelStore.loaded.collectIn(viewModelScope) { loaded = it }

        unreadStore.states.collectIn(viewModelScope) { readStates = it }
        presenceStore.presences.collectIn(viewModelScope) { presences = it }
        guildSettingsStore.settings.collectIn(viewModelScope) { dmSettings = it[0L] }
    }
}
