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
import tools.senko.opencord.gateway.event.GuildCreateEvent
import tools.senko.opencord.gateway.event.ThreadCreateEvent
import tools.senko.opencord.gateway.event.ThreadDeleteEvent
import tools.senko.opencord.gateway.event.ThreadListSyncEvent
import tools.senko.opencord.gateway.event.ThreadUpdateEvent
import tools.senko.opencord.rest.models.ApiChannel
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.util.MentionNames
import kotlinx.coroutines.CancellationException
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

    /** Stores threads fetched by other means (a forum's posts, a thread just created) */
    suspend fun putThreads(threads: List<ApiChannel>)

    /** The next account's READY hasn't been stored yet; the cache itself is cleared separately */
    fun clear()
}

class ChannelStoreImpl(
    gateway: DiscordGateway,
    private val cache: CacheDatabase,
    private val api: DiscordApiService,
    private val permissionStore: PermissionStore,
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
            (cache.channels().getChannel(channelId)?.toDomain()
                ?: run {
                    // The cache can be empty right after a start (it lives in cacheDir), so a
                    // channel may only be known once the gateway's READY has been stored
                    if (readyStored.value) return@run null
                    withTimeoutOrNull(READY_TIMEOUT_MS) { readyStored.first { it } }
                        ?: return@run null
                    cache.channels().getChannel(channelId)?.toDomain()
                }
                ?: fetchFromApi(channelId))
                ?.also { MentionNames.putChannel(it.id, it.name) }
        }
    }

    /**
     * Threads that the user isn't in (a forum post, an archived thread) aren't sent by the
     * gateway, so they're fetched when opened. DMs are left to PrivateChannelStore.
     */
    private suspend fun fetchFromApi(channelId: Long): DomainChannel? {
        val channel = try {
            api.getChannel(channelId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        }
        val guildId = channel.guildId?.value ?: return null
        permissionStore.putChannel(channel)
        cache.channels().insertChannel(channel.toEntity(guildId))
        return channel.toDomain()
    }

    override suspend fun putThreads(threads: List<ApiChannel>) {
        withContext(Dispatchers.IO) {
            threads.forEach { permissionStore.putChannel(it) }
            val entities = threads.mapNotNull { thread -> thread.guildId?.value?.let { thread.toEntity(it) } }
            cache.channels().insertChannels(entities)
            entities.forEach {
                MentionNames.putChannel(it.id, it.name)
                events.emit(ChannelEvent.Update(it.toDomain()))
            }
        }
    }

    override fun clear() {
        readyStored.value = false
    }

    override suspend fun fetchChannels(guildId: Long): List<DomainChannel> {
        return withContext(Dispatchers.IO) {
            cache.channels().getChannels(guildId)
                .map { it.toDomain() }
                .onEach { MentionNames.putChannel(it.id, it.name) }
        }
    }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            val channels = event.data.guilds.flatMap { guild ->
                (guild.channels.orEmpty() + guild.threads.orEmpty()).map { it.toEntity(guild.id.value) }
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

        // A guild joined (or becoming available) during the session
        gateway.onEvent<GuildCreateEvent> { event ->
            val guildId = event.data.id.value
            val channels = (event.data.channels.orEmpty() + event.data.threads.orEmpty())
                .map { it.toEntity(guildId) }
            if (channels.isEmpty()) return@onEvent
            cache.runInTransaction {
                cache.channels().deleteChannelsByGuild(guildId)
                cache.channels().insertChannels(channels)
            }
            replaceEvents.emit(channels.map { it.toDomain() })
        }

        val onThread: suspend (ApiChannel, Boolean) -> Unit = { thread, isNew ->
            val guildId = thread.guildId?.value
            if (guildId != null) {
                // Updates may leave out the name and other fields; keep what's known
                val known = cache.channels().getChannel(thread.id.value)
                val entity = thread.toEntity(guildId).let { new ->
                    if (known != null && new.name.isEmpty()) new.copy(name = known.name) else new
                }
                cache.channels().insertChannel(entity)
                MentionNames.putChannel(entity.id, entity.name)
                events.emit(if (isNew && known == null) ChannelEvent.Add(entity.toDomain()) else ChannelEvent.Update(entity.toDomain()))
            }
        }
        gateway.onEvent<ThreadCreateEvent> { onThread(it.data, true) }
        gateway.onEvent<ThreadUpdateEvent> { onThread(it.data, false) }
        gateway.onEvent<ThreadDeleteEvent> {
            val threadId = it.data.id.value
            events.emit(ChannelEvent.Delete(threadId))
            cache.runInTransaction {
                cache.channels().deleteChannel(threadId)
                cache.messages().deleteByChannel(threadId)
            }
        }
        gateway.onEvent<ThreadListSyncEvent> { event ->
            event.data.threads.forEach { onThread(it.copy(guildId = event.data.guildId), true) }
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
