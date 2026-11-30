package tools.senko.opencord.store

import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import tools.senko.opencord.db.database.CacheDatabase
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.ChannelDeleteEvent
import tools.senko.opencord.gateway.event.MessageCreateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.onEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext

/**
 * A pair of channelId -> lastMessageId
 */
typealias LastMessageEventData = Pair<Long, Long>
typealias LastMessageEvent = Event<LastMessageEventData, Nothing, Long>

interface LastMessageStore {
    fun observeChannel(channelId: Long): Flow<LastMessageEvent>

    suspend fun getLastMessageId(channelId: Long): Long?

    /** The newest message id of every channel and DM, for unread summaries */
    val lastMessageIds: StateFlow<Map<Long, Long>>
}

class LastMessageStoreImpl(
    gateway: DiscordGateway,
    private val cache: CacheDatabase,
) : LastMessageStore {
    private val _events = MutableSharedFlow<LastMessageEvent>()
    private val _lastMessageIds = MutableStateFlow<Map<Long, Long>>(emptyMap())
    override val lastMessageIds: StateFlow<Map<Long, Long>> = _lastMessageIds.asStateFlow()

    override fun observeChannel(channelId: Long): Flow<LastMessageEvent> {
        return _events.filter { event ->
            event.fold(
                onAdd = { (id) -> id == channelId },
                onUpdate = { false },
                onDelete = { id -> id == channelId },
            )
        }
    }

    override suspend fun getLastMessageId(channelId: Long): Long? {
        return withContext(Dispatchers.IO) {
            cache.channels().getLastMessageId(channelId)
        }
    }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            val ids = mutableMapOf<Long, Long>()
            for (guild in event.data.guilds) {
                for (channel in guild.channels ?: continue) {
                    ids[channel.id.value] = channel.lastMessageId?.value ?: continue
                }
            }
            for (channel in event.data.privateChannels) {
                ids[channel.id.value] = channel.lastMessageId?.value ?: continue
            }
            _lastMessageIds.value = ids

            for (guild in event.data.guilds) {
                for (channel in guild.channels ?: continue) {
                    val lastMessageId = channel.lastMessageId ?: continue
                    _events.emit(LastMessageEvent.Add(channel.id.value to lastMessageId.value))
                }
            }

            // cache updated by inserting channels in ChannelStore (lastMessageId lives on EntityChannel)
        }

        gateway.onEvent<MessageCreateEvent> { event ->
            val messageId = event.data.id.value
            val channelId = event.data.channelId.value

            _lastMessageIds.update { it + (channelId to messageId) }
            _events.emit(LastMessageEvent.Add(channelId to messageId))
            cache.channels().setLastMessageId(channelId, messageId)
        }

        gateway.onEvent<ChannelDeleteEvent> { event ->
            _events.emit(LastMessageEvent.Delete(event.data.id.value))
        }
    }
}
