package tools.senko.opencord.store

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import tools.senko.opencord.domain.channel.DomainPrivateChannel
import tools.senko.opencord.domain.channel.isPrivate
import tools.senko.opencord.domain.channel.toDomainPrivate
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.ChannelCreateEvent
import tools.senko.opencord.gateway.event.ChannelDeleteEvent
import tools.senko.opencord.gateway.event.ChannelUpdateEvent
import tools.senko.opencord.gateway.event.MessageCreateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.onEvent

/**
 * DMs and group DMs. READY sends all of them on every connection, so they're
 * only kept in memory.
 */
interface PrivateChannelStore {
    /** Newest activity first */
    val channels: StateFlow<List<DomainPrivateChannel>>

    /** Whether this session's READY came, so an empty [channels] really means no DMs */
    val loaded: StateFlow<Boolean>

    fun getChannel(channelId: Long): DomainPrivateChannel?

    /** Like [getChannel], but waits for this session's READY first if it hasn't come yet */
    suspend fun fetchChannel(channelId: Long): DomainPrivateChannel?

    /** Forgets the current account's data, for switching accounts */
    fun clear()
}

class PrivateChannelStoreImpl(
    gateway: DiscordGateway,
) : PrivateChannelStore {
    private val byId = mutableMapOf<Long, DomainPrivateChannel>()
    private val _channels = MutableStateFlow<List<DomainPrivateChannel>>(emptyList())
    override val channels = _channels.asStateFlow()

    private val ready = MutableStateFlow(false)
    override val loaded: StateFlow<Boolean> = ready.asStateFlow()

    override fun getChannel(channelId: Long): DomainPrivateChannel? {
        return synchronized(byId) { byId[channelId] }
    }

    override suspend fun fetchChannel(channelId: Long): DomainPrivateChannel? {
        if (!ready.value) {
            withTimeoutOrNull(30_000L) { ready.first { it } }
        }
        return getChannel(channelId)
    }

    override fun clear() {
        ready.value = false
        update { clear() }
    }

    private inline fun update(block: MutableMap<Long, DomainPrivateChannel>.() -> Unit) {
        synchronized(byId) {
            byId.block()
            _channels.value = byId.values.sortedByDescending { it.sortKey }
        }
    }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            val users = event.data.users.associateBy { it.id.value }
            val channels = event.data.privateChannels
                .filter { it.isPrivate }
                .map { it.toDomainPrivate(users) }

            update {
                clear()
                channels.forEach { put(it.id, it) }
            }
            ready.value = true
        }

        gateway.onEvent<ChannelCreateEvent>({ it.data.isPrivate }) { event ->
            val channel = event.data.toDomainPrivate()
            update { put(channel.id, channel) }
        }

        gateway.onEvent<ChannelUpdateEvent>({ it.data.isPrivate }) { event ->
            val channel = event.data.toDomainPrivate()
            update {
                // Updates may leave out the recipients; keep the ones already known
                val known = this[channel.id]
                put(
                    channel.id,
                    if (channel.recipients.isEmpty() && known != null) {
                        channel.copy(
                            recipients = known.recipients,
                            name = if (event.data.name.isBlank()) known.name else channel.name,
                            iconUrl = channel.iconUrl ?: known.iconUrl,
                        )
                    } else channel,
                )
            }
        }

        gateway.onEvent<ChannelDeleteEvent>({ it.data.isPrivate }) { event ->
            update { remove(event.data.id.value) }
        }

        gateway.onEvent<MessageCreateEvent>({ it.data.guildId == null }) { event ->
            val channelId = event.data.channelId.value
            update {
                val channel = this[channelId] ?: return@update
                put(channelId, channel.copy(lastMessageId = event.data.id.value))
            }
        }
    }
}
