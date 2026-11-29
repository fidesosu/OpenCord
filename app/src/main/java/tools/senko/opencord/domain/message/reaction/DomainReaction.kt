package tools.senko.opencord.domain.message.reaction

import androidx.compose.runtime.Immutable
import tools.senko.opencord.db.entity.reactions.EntityReaction
import tools.senko.opencord.domain.emoji.*
import tools.senko.opencord.rest.models.reaction.ApiReaction

@Immutable
data class DomainReaction(
    val count: Int,
    val meReacted: Boolean,
    val emoji: DomainEmoji,
)

fun ApiReaction.toDomain(): DomainReaction {
    return DomainReaction(
        count = count,
        meReacted = meReacted,
        emoji = emoji.toDomain(),
    )
}

fun EntityReaction.toDomain(): DomainReaction {
    val emoji = when {
        emojiId > 0L -> DomainGuildEmoji(
            id = emojiId,
            name = emojiName,
            animated = animated,
        )
        emojiName.isNotEmpty() -> DomainUnicodeEmoji(
            emoji = emojiName,
        )
        else -> DomainUnknownEmoji
    }

    return DomainReaction(
        count = count,
        meReacted = meReacted,
        emoji = emoji,
    )
}
