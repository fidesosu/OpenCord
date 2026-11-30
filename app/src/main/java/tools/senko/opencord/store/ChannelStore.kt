package tools.senko.opencord.store

import tools.senko.opencord.db.database.CacheDatabase
import tools.senko.opencord.db.entity.channel.toEntity
import tools.senko.opencord.domain.channel.DomainChannel
import tools.senko.opencord.domain.channel.toDomain
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.ChannelCreateEvent
import tools.senko.opencord.gateway.event.ChannelDeleteEvent
import tools.senko.opencord.gateway.event.ChannelUpdateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.onEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext

typealias ChannelEvent = Event<DomainChannel, DomainChannel, Long>

interface ChannelStore {
    fun observeChannel(channelId: Long): Flow<ChannelEvent>
    fun observeChannels(guildId: Long): Flow<ChannelEvent>
    fun observeChannelsReplace(guildId: Long): Flow<List<DomainChannel>>

    suspend fun fetchChannel(channelId: Long): DomainChannel?
    suspend fun fetchChannels(guildId: Long): List<DomainChannel>
}

class ChannelStoreImpl(
    gateway: DiscordGateway,
    private val cache: CacheDatabase,
) : ChannelStore {
    private val events = MutableSharedFlow<ChannelEvent>()
    private val replaceEvents = MutableSharedFlow<List<DomainChannel>>()

    /** Whether this session's READY channels are in the cache yet */
    private val readyStored = MutableStateFlow(false)

    override fun observeChannel(channelId: Long): Flow<ChannelEvent> {
        return events.filter { event ->
            event.fold(
                onAdd = { it.id == channelId },
                onUpdate = { it.id == channelId },
                onDelete = { it == channelId },
            )
        }
    }

    override fun observeChannels(guildId: Long): Flow<ChannelEvent> {
        return events.filter { event ->
            event.fold(
                onAdd = { it.guildId == guildId },
                onUpdate = { it.guildId == guildId },
                onDelete = { it == guildId },
            )
        }
    }

    override fun observeChannelsReplace(guildId: Long): Flow<List<DomainChannel>> {
        return replaceEvents.filter {
            it.getOrNull(0)?.guildId == guildId
        }
    }

    override suspend fun fetchChannel(channelId: Long): DomainChannel? {
        return withContext(Dispatchers.IO) {
            cache.channels().getChannel(channelId)?.toDomain()
                ?: run {
                    // The cache can be empty right after a start (it lives in cacheDir), so a
                    // channel may only be known once the gateway's READY has been stored
                    if (readyStored.value) return@run null
                    withTimeoutOrNull(READY_TIMEOUT_MS) { readyStored.first { it } }
                        ?: return@run null
                    cache.channels().getChannel(channelId)?.toDomain()
                }
        }
    }

    override suspend fun fetchChannels(guildId: Long): List<DomainChannel> {
        return withContext(Dispatchers.IO) {
            cache.channels().getChannels(guildId)
                .map { it.toDomain() }
        }
    }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            val channels = event.data.guilds.flatMap { guild ->
                guild.channels?.map { it.toEntity(guild.id.value) } ?: emptyList()
            }

            val replaceChannels = channels.groupByTo(
                mutableMapOf(),
                keySelector = { it.guildId },
                valueTransform = { it.toDomain() },
            )

            channels.forEach { MentionNames.putChannel(it.id, it.name) }
            replaceChannels.values.forEach { replaceEvents.emit(it) }

            cache.channels().replaceAllChannels(channels)
            readyStored.value = true
        }

        gateway.onEvent<ChannelCreateEvent> {
            // DMs have no guild; PrivateChannelStore keeps those
            val guildId = it.data.guildId?.value
                ?: return@onEvent

            events.emit(ChannelEvent.Add(it.data.toDomain()))
            MentionNames.putChannel(it.data.id.value, it.data.name)
            cache.channels().insertChannel(it.data.toEntity(guildId))
        }

        gateway.onEvent<ChannelUpdateEvent> {
            val guildId = it.data.guildId?.value
                ?: return@onEvent

            events.emit(ChannelEvent.Update(it.data.toDomain()))
            MentionNames.putChannel(it.data.id.value, it.data.name)
            cache.channels().insertChannel(it.data.toEntity(guildId))
        }

        gateway.onEvent<ChannelDeleteEvent> {
            val channelId = it.data.id.value

            events.emit(ChannelEvent.Delete(channelId))

            cache.runInTransaction {
                cache.channels().deleteChannel(channelId)
                cache.messages().deleteByChannel(channelId)
            }
        }
    }
}

private const val READY_TIMEOUT_MS = 30_000L
