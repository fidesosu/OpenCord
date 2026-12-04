package tools.senko.opencord.store

import tools.senko.opencord.db.database.CacheDatabase
import tools.senko.opencord.db.entity.reactions.EntityReaction
import com.github.materiiapps.partial.getOrElse
import tools.senko.opencord.db.entity.reactions.toEntity
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.domain.emoji.toDomain
import tools.senko.opencord.domain.message.reaction.DomainReaction
import tools.senko.opencord.domain.message.reaction.toDomain
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.MessageCreateEvent
import tools.senko.opencord.gateway.event.MessageReactionAddEvent
import tools.senko.opencord.gateway.event.MessageReactionRemoveAllEvent
import tools.senko.opencord.gateway.event.MessageReactionRemoveEvent
import tools.senko.opencord.gateway.event.MessageReactionRemoveEmojiEvent
import tools.senko.opencord.gateway.onEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter

/**
 * Represents a reaction count being modified (U) or all the reactions being removed from a message (D).
 * "Adding" a reaction cannot be possible since it would require a fetch to verify that no reactions already exist on a message that isn't cached.
 */
typealias ReactionEvent = Event<Nothing, ReactionUpdateData, ReactionRemoveAllData>

data class ReactionUpdateData(
    val emoji: DomainEmoji,
    val channelId: Long,
    val messageId: Long,
    val countDiff: Int,
    val meReacted: Boolean?,
)

/** Reactions removed from a message: all of them, or only the ones with [emoji] */
data class ReactionRemoveAllData(
    val messageId: Long,
    val channelId: Long,
    val emoji: DomainEmoji? = null,
)

interface ReactionStore {
    fun observeChannel(channelId: Long): Flow<ReactionEvent>

    /**
     * Returns reactions ordered by the index received and/or time from gateway
     */
    fun getReactions(messageId: Long): List<DomainReaction>

    /** [getReactions] for many messages in one query, by message id */
    fun getReactions(messageIds: List<Long>): Map<Long, List<DomainReaction>>
}

class ReactionStoreImpl(
    gateway: DiscordGateway,
    private val cache: CacheDatabase,
    private val currentUserStore: CurrentUserStore,
) : ReactionStore {
    private val _events = MutableSharedFlow<ReactionEvent>()

    override fun observeChannel(channelId: Long): Flow<ReactionEvent> {
        return _events.filter { event ->
            event.fold(
                onAdd = { false },
                onUpdate = { it.channelId == channelId },
                onDelete = { it.channelId == channelId },
            )
        }
    }

    override fun getReactions(messageIds: List<Long>): Map<Long, List<DomainReaction>> {
        if (messageIds.isEmpty()) return emptyMap()
        // SQLite limits bound parameters (999 on old versions), so query in chunks
        return messageIds.chunked(500)
            .flatMap { cache.reactions().getReactionsForMessages(it) }
            .groupBy { it.messageId }
            .mapValues { (_, reactions) -> reactions.sortedBy { it.reactionCreated }.map { it.toDomain() } }
    }

    override fun getReactions(messageId: Long): List<DomainReaction> {
        return cache.reactions().getReactions(messageId)
            .sortedBy { it.reactionCreated }
            .map { it.toDomain() }
    }

    init {
        gateway.onEvent<MessageCreateEvent> { event ->
            val reactions = event.data.reactions
                ?: return@onEvent
            val messageId = event.data.id.value
            val guildId = event.data.guildId?.value

            cache.reactions().insertReactions(reactions.map { it.toEntity(messageId, guildId) })
        }

        gateway.onEvent<MessageReactionAddEvent> { event ->
            val messageId = event.data.messageId.value
            // The cache stores a missing id as 0 and a missing name as ""
            val emojiId = event.data.emoji.id?.value ?: 0
            val emojiName = event.data.emoji.name ?: ""

            val currentUserId = currentUserStore.getCurrentUser()?.id
            // null keeps the stored value, so someone else reacting doesn't clear ours
            val meReacted = if (event.data.userId.value == currentUserId) true else null

            _events.emit(
                ReactionEvent.Update(
                    ReactionUpdateData(
                        emoji = event.data.emoji.toDomain(),
                        messageId = messageId,
                        channelId = event.data.channelId.value,
                        countDiff = 1,
                        meReacted = meReacted,
                    ),
                ),
            )

            cache.reactions().insertIfMissing(
                EntityReaction(
                    messageId = messageId,
                    messageGuildId = event.data.guildId?.value,
                    emojiName = emojiName,
                    emojiId = emojiId,
                    animated = event.data.emoji.animated.getOrElse { false },
                )
            )
            cache.reactions().updateReaction(messageId, emojiId, emojiName, meReacted, countDiff = 1)
        }

        gateway.onEvent<MessageReactionRemoveEvent> { event ->
            val messageId = event.data.messageId.value
            // The cache stores a missing id as 0 and a missing name as ""
            val emojiId = event.data.emoji.id?.value ?: 0
            val emojiName = event.data.emoji.name ?: ""

            val currentUserId = currentUserStore.getCurrentUser()?.id
            val meReacted = if (event.data.userId.value == currentUserId) false else null

            _events.emit(
                ReactionEvent.Update(
                    ReactionUpdateData(
                        emoji = event.data.emoji.toDomain(),
                        messageId = messageId,
                        channelId = event.data.channelId.value,
                        countDiff = -1,
                        meReacted = meReacted,
                    ),
                ),
            )

            cache.reactions().updateReaction(messageId, emojiId, emojiName, meReacted, countDiff = -1)
        }

        gateway.onEvent<MessageReactionRemoveAllEvent> { event ->
            val messageId = event.data.messageId.value

            _events.emit(
                ReactionEvent.Delete(
                    ReactionRemoveAllData(
                        messageId = messageId,
                        channelId = event.data.channelId.value,
                    ),
                ),
            )

            cache.reactions().deleteByMessage(messageId)
        }

        gateway.onEvent<MessageReactionRemoveEmojiEvent> { event ->
            val messageId = event.data.messageId.value

            _events.emit(
                ReactionEvent.Delete(
                    ReactionRemoveAllData(
                        messageId = messageId,
                        channelId = event.data.channelId.value,
                        emoji = event.data.emoji.toDomain(),
                    ),
                ),
            )

            // The cache stores a missing id as 0 and a missing name as ""
            cache.reactions().deleteEmoji(messageId, event.data.emoji.id?.value ?: 0, event.data.emoji.name ?: "")
        }
    }
}
