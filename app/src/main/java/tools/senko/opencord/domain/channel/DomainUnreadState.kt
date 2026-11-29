package tools.senko.opencord.domain.channel

import androidx.compose.runtime.Immutable
import tools.senko.opencord.db.entity.channel.EntityUnreadState

@Immutable
data class DomainUnreadState(
    val channelId: Long,
    val mentionCount: Int,
    val lastMessageId: Long,
)

fun EntityUnreadState.toDomain(): DomainUnreadState {
    return DomainUnreadState(
        channelId = channelId,
        mentionCount = mentionCount,
        lastMessageId = lastMessageId,
    )
}
