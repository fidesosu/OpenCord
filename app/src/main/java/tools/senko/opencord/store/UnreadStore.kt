package tools.senko.opencord.store

import tools.senko.opencord.notifications.IncomingMessage
import tools.senko.opencord.notifications.NotificationRules
import tools.senko.opencord.util.Logger
import tools.senko.opencord.rest.service.DiscordApiService
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import tools.senko.opencord.db.database.CacheDatabase
import tools.senko.opencord.db.entity.channel.EntityUnreadState
import tools.senko.opencord.domain.channel.DomainUnreadState
import tools.senko.opencord.domain.channel.toDomain
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.ChannelDeleteEvent
import tools.senko.opencord.gateway.event.MessageAckEvent
import tools.senko.opencord.gateway.event.MessageCreateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.onEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

typealias UnreadEvent = Event<DomainUnreadState, Nothing, Long>
typealias MentionCountEvent = Event<Int, Int, Nothing>

interface UnreadStore {
    /**
     * Observes new unread states for a channel.
     * Flow event details:
     * - Add -> A full replacement of an unread state
     * - Update -> Does not exist
     * - Delete -> Deletion of the observed channel (channelId)
     */
    fun observeUnreadState(channelId: Long): Flow<UnreadEvent>

    /**
     * Observes a change in the mention count for a channel.
     * Flow event details:
     * - Add -> The new replacement mention count
     * - Update -> The difference (+/-) in mention count
     * - Delete -> Does not exist
     */
    fun observeMentionCount(channelId: Long): Flow<MentionCountEvent>

    suspend fun getChannel(channelId: Long): DomainUnreadState?

    /** Every channel's read state, for summaries like a guild's unread badge */
    val states: StateFlow<Map<Long, DomainUnreadState>>

    /**
     * Marks [channelId] read up to [messageId], locally right away and then on Discord.
     * Does nothing when it's already read that far.
     */
    suspend fun ack(channelId: Long, messageId: Long)

    /** Marks several channels read at once (channel id to newest message id) */
    suspend fun ackAll(readUpTo: Map<Long, Long>)

    /**
     * "Mark unread": [messageId] and everything after it become unread. The chat stops marking
     * the channel read while it stays open, like the official client.
     */
    suspend fun markUnread(channelId: Long, messageId: Long)

    /** Whether the user marked the channel unread and hasn't left it since */
    fun isManuallyUnread(channelId: Long): Boolean
    fun clearManualUnread(channelId: Long)
}

class UnreadStoreImpl(
    gateway: DiscordGateway,
    private val cache: CacheDatabase,
    private val api: DiscordApiService,
    private val logger: Logger,
    private val permissionStore: PermissionStore,
    private val guildSettingsStore: GuildSettingsStore,
) : UnreadStore {
    private val _states = MutableStateFlow<Map<Long, DomainUnreadState>>(emptyMap())
    override val states: StateFlow<Map<Long, DomainUnreadState>> = _states.asStateFlow()

    private suspend fun setState(state: DomainUnreadState) {
        _states.update { it + (state.channelId to state) }
        _unreadEvents.emit(UnreadEvent.Add(state))
        withContext(Dispatchers.IO) {
            cache.unreadStates().insertState(
                EntityUnreadState(
                    channelId = state.channelId,
                    mentionCount = state.mentionCount,
                    lastMessageId = state.lastMessageId,
                )
            )
        }
    }

    private val manualUnread = java.util.concurrent.ConcurrentHashMap.newKeySet<Long>()

    override fun isManuallyUnread(channelId: Long) = channelId in manualUnread
    override fun clearManualUnread(channelId: Long) {
        manualUnread -= channelId
    }

    override suspend fun markUnread(channelId: Long, messageId: Long) {
        // Read up to just before the message (snowflakes are ordered by time)
        val readUpTo = messageId - 1
        val mentions = _states.value[channelId]?.mentionCount ?: 0
        manualUnread += channelId
        setState(DomainUnreadState(channelId = channelId, mentionCount = mentions, lastMessageId = readUpTo))
        api.ackManual(channelId, readUpTo, mentions)
    }

    override suspend fun ackAll(readUpTo: Map<Long, Long>) {
        val needed = readUpTo.filter { (channelId, messageId) ->
            val current = _states.value[channelId]
            current == null || current.lastMessageId < messageId || current.mentionCount > 0
        }
        if (needed.isEmpty()) return
        for ((channelId, messageId) in needed) {
            setState(DomainUnreadState(channelId = channelId, mentionCount = 0, lastMessageId = messageId))
        }
        api.ackBulk(needed)
    }

    override suspend fun ack(channelId: Long, messageId: Long) {
        val current = _states.value[channelId]
        if (current != null && current.lastMessageId >= messageId && current.mentionCount == 0) return

        setState(DomainUnreadState(channelId = channelId, mentionCount = 0, lastMessageId = messageId))
        try {
            api.ackMessage(channelId, messageId)
        } catch (e: Exception) {
            logger.warn("UnreadStore", "Failed to ack $channelId/$messageId", e)
        }
    }

    private val _unreadEvents = MutableSharedFlow<UnreadEvent>()
    private val _mentionCountEvents = MutableSharedFlow<Pair<Long, MentionCountEvent>>()

    private var currentUserId: Long? = null

    override fun observeUnreadState(channelId: Long): Flow<UnreadEvent> {
        return _unreadEvents.filter { event ->
            event.fold(
                onAdd = { it.channelId == channelId },
                onUpdate = { false },
                onDelete = { it == channelId },
            )
        }
    }

    override fun observeMentionCount(channelId: Long): Flow<MentionCountEvent> {
        return _mentionCountEvents
            .filter { (eventGuildId) -> channelId == eventGuildId }
            .map { (_, event) -> event }
    }

    override suspend fun getChannel(channelId: Long): DomainUnreadState? {
        return withContext(Dispatchers.IO) {
            cache.unreadStates().getUnreadState(channelId)?.toDomain()
        }
    }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            val states = event.data.readState.entries.filter { it.readStateType == 0 }.map {
                EntityUnreadState(
                    channelId = it.channelId,
                    mentionCount = it.mentionCount,
                    lastMessageId = it.lastMessageId,
                )
            }

            currentUserId = event.data.user.id.value
            _states.value = states.associate { it.channelId to it.toDomain() }
            states.forEach { _unreadEvents.emit(UnreadEvent.Add(it.toDomain())) }
            cache.unreadStates().replaceAllStates(states)
        }

        gateway.onEvent<MessageCreateEvent> { event ->
            // Our own messages count as read (Discord acks them for us)
            if (event.data.author.id.value == currentUserId) {
                val channelId = event.data.channelId.value
                val mentions = _states.value[channelId]?.mentionCount ?: 0
                setState(DomainUnreadState(channelId, mentions, event.data.id.value))
                return@onEvent
            }

            val channelId = event.data.channelId.value
            val guildId = event.data.guildId?.value ?: permissionStore.guildOf(channelId)
            val settings = guildSettingsStore.settings.value[guildId ?: 0L]
            val incoming = IncomingMessage(
                authorId = event.data.author.id.value,
                channelId = channelId,
                parentChannelIds = emptyList(),
                guildId = guildId,
                mentionedUserIds = event.data.mentions.map { it.id.value },
                mentionedRoleIds = event.data.mentionRoles.map { it.value },
                mentionsEveryone = event.data.mentionEveryone,
            )
            // Like Discord's own count: role mentions count, suppressed @everyone/@roles don't,
            // and neither do messages in muted DMs. Mentions in muted guild channels still count.
            val meMentioned = NotificationRules.mentionsMe(
                message = incoming,
                myUserId = currentUserId ?: return@onEvent,
                myRoleIds = guildId?.let { permissionStore.myRoles(it) }.orEmpty(),
                settings = settings,
            ) && !(guildId == null && NotificationRules.isMuted(settings, listOf(channelId), System.currentTimeMillis()))

            if (meMentioned) {
                _states.update { states ->
                    val state = states[channelId] ?: DomainUnreadState(channelId, 0, 0)
                    states + (channelId to state.copy(mentionCount = state.mentionCount + 1))
                }
                _mentionCountEvents.emit(channelId to MentionCountEvent.Update(1))
                cache.unreadStates().incrementMentionCount(channelId)
            }
        }

        gateway.onEvent<MessageAckEvent> { event ->
            setState(
                DomainUnreadState(
                    channelId = event.data.channelId,
                    mentionCount = event.data.mentionCount ?: 0,
                    lastMessageId = event.data.messageId,
                )
            )
        }

        gateway.onEvent<ChannelDeleteEvent> { event ->
            val channelId = event.data.id.value

            _states.update { it - channelId }
            _unreadEvents.emit(UnreadEvent.Delete(channelId))
            cache.unreadStates().deleteUnreadState(channelId)
        }
    }
}
