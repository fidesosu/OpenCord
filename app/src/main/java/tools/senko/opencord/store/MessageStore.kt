package tools.senko.opencord.store

import androidx.room.withTransaction
import tools.senko.opencord.db.database.CacheDatabase
import tools.senko.opencord.db.entity.message.EntityMessage
import tools.senko.opencord.db.entity.message.toEntity
import tools.senko.opencord.db.entity.message.toIdList
import tools.senko.opencord.db.entity.reactions.toEntity
import tools.senko.opencord.db.entity.user.toEntity
import tools.senko.opencord.domain.attachment.toDomain
import tools.senko.opencord.domain.embed.toDomain
import tools.senko.opencord.domain.message.DomainMessage
import tools.senko.opencord.domain.message.merge
import tools.senko.opencord.domain.message.prerender
import tools.senko.opencord.domain.message.toDomain
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.dto.MessageDeleteData
import tools.senko.opencord.gateway.event.MessageCreateEvent
import tools.senko.opencord.gateway.event.MessageDeleteBulkEvent
import tools.senko.opencord.gateway.event.MessageDeleteEvent
import tools.senko.opencord.gateway.event.MessageUpdateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.notifications.AppVisibility
import tools.senko.opencord.rest.models.message.ApiMessage
import tools.senko.opencord.rest.models.message.ApiMessageFlags
import tools.senko.opencord.rest.models.ApiSnowflake
import tools.senko.opencord.rest.models.message.toApi
import tools.senko.opencord.rest.service.DiscordApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

typealias MessageEvent = Event<DomainMessage, DomainMessage, MessageDeleteData>

interface MessageStore {
    fun observeChannel(channelId: Long): Flow<MessageEvent>
    fun observeMessage(messageId: Long): Flow<MessageEvent>

    suspend fun fetchPinnedMessages(channelId: Long): List<DomainMessage>
    /** @param refresh skip the cache, e.g. when messages may have been missed while disconnected */
    suspend fun fetchMessages(
        channelId: Long,
        after: Long? = null,
        around: Long? = null,
        before: Long? = null,
        refresh: Boolean = false,
    ): List<DomainMessage>

    suspend fun getMessage(messageId: Long): DomainMessage?

    /** Forgets a bot answer only this user saw, once they dismiss it */
    fun dismissEphemeral(messageId: Long)

    /** Forgets the current account's data, for switching accounts */
    fun clear()
}

class MessageStoreImpl(
    gateway: DiscordGateway,
    private val api: DiscordApiService,
    private val cache: CacheDatabase,
) : MessageStore {
    private val events = MutableSharedFlow<MessageEvent>()

    // Channels whose newest messages / pins were fetched from the API since the last READY.
    // Only those can be trusted from the cache: anything older may have gaps from while
    // the app was closed, and its attachment links expire (Discord signs CDN URLs for ~24 h).
    private val freshChannels = ConcurrentHashMap.newKeySet<Long>()
    private val freshPins = ConcurrentHashMap.newKeySet<Long>()

    /** Bot answers only this user sees (they can't be fetched again), while the app runs */
    private val ephemeral = ConcurrentHashMap<Long, DomainMessage>()

    override fun observeChannel(channelId: Long): Flow<MessageEvent> {
        return events.filter { event ->
            event.fold(
                onAdd = { it.channelId == channelId },
                onUpdate = { it.channelId == channelId },
                onDelete = { it.channelId.value == channelId },
            )
        }
    }

    override fun observeMessage(messageId: Long): Flow<MessageEvent> {
        return events.filter { event ->
            event.fold(
                onAdd = { it.id == messageId },
                onUpdate = { it.id == messageId },
                onDelete = { it.messageId.value == messageId },
            )
        }
    }

    private suspend fun constructDomainMessage(
        message: EntityMessage,
        cachedUsers: MutableMap<Long, DomainUser?> = mutableMapOf()
    ): DomainMessage? {
        return cache.withTransaction {
            val author = cachedUsers.computeIfAbsent(message.authorId) {
                cache.users().getUser(message.authorId)?.toDomain()
            } ?: return@withTransaction null

            val attachments = if (!message.hasAttachments) null else {
                cache.attachments().getAttachments(message.id)
            }

            val referencedMessage = message.referencedMessageId?.let {
                cache.messages().getMessage(it)
            }

            val embeds = if (!message.hasEmbeds) null else {
                cache.embeds().getEmbeds(message.id)
            }

            val mentions = message.mentionIds.toIdList().mapNotNull { id ->
                cachedUsers.computeIfAbsent(id) { cache.users().getUser(id)?.toDomain() }
            }

            message.toDomain(
                author = author,
                mentions = mentions,
                referencedMessage = referencedMessage?.let {
                    constructDomainMessage(it, cachedUsers)
                },
                embeds = embeds?.map { it.toDomain() },
                attachments = attachments?.map { it.toDomain() },
            )
        }
    }

    /**
     * Messages fetched over REST don't say which guild they're in; without it they'd look
     * like DM messages (wrong links, wrong permission checks), so it's taken from the channel.
     */
    private fun List<ApiMessage>.withGuild(channelId: Long): List<ApiMessage> {
        if (all { it.guildId != null }) return this
        val guildId = cache.channels().getChannel(channelId)?.guildId ?: return this
        return map { if (it.guildId == null) it.copy(guildId = ApiSnowflake(guildId)) else it }
    }

    private suspend fun storeMessages(messages: List<ApiMessage>) {
        cache.withTransaction {
            cache.users().apply {
                val users = messages
                    .flatMap { listOf(it.author) + it.mentions }
                    .distinctBy { it.id }
                    .map { it.toEntity() }

                insertUsers(users)
            }

            cache.messages().insertMessages(messages.map { it.toEntity() })

            cache.attachments().insertAttachments(
                messages.flatMap { msg ->
                    msg.attachments.map {
                        it.toEntity(messageId = msg.id.value)
                    }
                },
            )

            cache.embeds().insertEmbeds(
                messages.flatMap { msg ->
                    msg.embeds.mapIndexed { i, embed ->
                        embed.toEntity(
                            messageId = msg.id.value,
                            embedIndex = i,
                        )
                    }
                },
            )

            cache.reactions().insertReactions(
                messages.flatMap { msg ->
                    msg.reactions?.mapIndexed { index, it ->
                        it.toEntity(msg.id.value, msg.guildId?.value, reactionCreated = index.toLong())
                    } ?: emptyList()
                },
            )
        }
    }

    override suspend fun fetchPinnedMessages(channelId: Long): List<DomainMessage> {
        return withContext(Dispatchers.IO) {
            val pinsStored = cache.channels().isChannelPinsStored(channelId)
                ?: false

            if (pinsStored && channelId in freshPins) {
                cache.messages().getPinnedMessages(channelId)
                    .mapNotNull { constructDomainMessage(it) }
            } else {
                val messages = api.getChannelPins(channelId).withGuild(channelId)

                storeMessages(messages)
                cache.channels().setChannelPinsStored(channelId, true)
                freshPins += channelId
                messages.map { it.toDomain() }
            }
        }
    }

    override suspend fun fetchMessages(
        channelId: Long,
        after: Long?,
        around: Long?,
        before: Long?,
        refresh: Boolean,
    ): List<DomainMessage> {
        return withContext(Dispatchers.IO) {
            val cachedMessages = when {
                after != null -> cache.messages().getMessagesAfter(channelId, 50, after)
                around != null -> cache.messages().getMessagesAround(channelId, 50, around)
                before != null -> cache.messages().getMessagesBefore(channelId, 50, before)
                else -> cache.messages().getMessagesLast(channelId, 50)
            }

            val isLatestPage = after == null && around == null && before == null
            val trusted = !isLatestPage || channelId in freshChannels

            val page = if (!refresh && trusted && cachedMessages.size >= 50) {
                cachedMessages.mapNotNull { constructDomainMessage(it) }
            } else {
                val messages = api.getChannelMessages(
                    channelId = channelId,
                    limit = 50,
                    before = before,
                    around = around,
                    after = after,
                ).withGuild(channelId)

                storeMessages(messages)
                if (isLatestPage) freshChannels += channelId
                messages.map { it.toDomain() }
            }

            // Bot answers only this user sees can't be fetched, so they're put back in the newest
            // page (where they were) for as long as the app runs
            if (isLatestPage) page.withEphemeral(channelId) else page
        }
    }

    private fun List<DomainMessage>.withEphemeral(channelId: Long): List<DomainMessage> {
        val oldest = minOfOrNull { it.id } ?: 0L
        val extra = ephemeral.values.filter { it.channelId == channelId && it.id > oldest }
        if (extra.isEmpty()) return this
        val ids = mapTo(HashSet()) { it.id }
        return this + extra.filter { it.id !in ids }
    }

    override fun dismissEphemeral(messageId: Long) {
        ephemeral.remove(messageId)
    }

    override fun clear() {
        ephemeral.clear()
        freshChannels.clear()
        freshPins.clear()
    }

    private suspend fun deleteMessages(deleted: List<MessageDeleteData>) {
        for (data in deleted) {
            events.emit(MessageEvent.Delete(data))
            ephemeral.remove(data.messageId.value)
        }

        cache.runInTransaction {
            for (data in deleted) {
                val messageId = data.messageId.value
                cache.messages().deleteMessage(messageId)
                cache.attachments().deleteAttachments(messageId)
                cache.embeds().deleteEmbeds(messageId)
            }
        }
    }

    override suspend fun getMessage(messageId: Long): DomainMessage? {
        return withContext(Dispatchers.IO) {
            cache.messages().getMessage(messageId)
                ?.let { constructDomainMessage(it) }
        }
    }

    init {
        // A new session may have missed messages, so every channel needs one fresh fetch again
        gateway.onEvent<ReadyEvent> {
            freshChannels.clear()
            freshPins.clear()
        }

        gateway.onEvent<MessageCreateEvent> { event ->
            val domain = event.data.toDomain()
            // On the gateway's thread, so the chat doesn't parse it while drawing it
            domain.prerender()
            events.emit(MessageEvent.Add(domain))
            if (((event.data.flags ?: 0) and ApiMessageFlags.EPHEMERAL) != 0) {
                // Only this session gets these; kept for their edits, never cached
                ephemeral[domain.id] = domain
            } else if (AppVisibility.activityAlive) {
                storeMessages(listOf(event.data))
            } else {
                // Only the notification service is running (every message of every server would
                // be written, and the cache is cleared on the next launch anyway). The channel's
                // cached latest page now misses this one, so it gets fetched again.
                freshChannels -= event.data.channelId.value
            }
        }

        gateway.onEvent<MessageUpdateEvent> { event ->
            val id = event.data.id.value
            ephemeral[id]?.let { message ->
                val newMessage = message.merge(event.data.toDomain()) ?: return@onEvent
                ephemeral[id] = newMessage
                newMessage.prerender()
                events.emit(MessageEvent.Update(newMessage))
                return@onEvent
            }
            val message = cache.messages().getMessage(id)
                ?.let { constructDomainMessage(it) }
                ?: return@onEvent

            val newMessage = message.merge(event.data.toDomain())
                ?: return@onEvent

            newMessage.prerender()
            events.emit(MessageEvent.Update(newMessage))
            storeMessages(listOf(newMessage.toApi()))
        }

        gateway.onEvent<MessageDeleteEvent> {
            deleteMessages(listOf(it.data))
        }

        gateway.onEvent<MessageDeleteBulkEvent> {
            deleteMessages(it.data.split())
        }
    }
}
