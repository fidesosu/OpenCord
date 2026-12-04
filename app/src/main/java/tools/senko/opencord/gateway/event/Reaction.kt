package tools.senko.opencord.gateway.event

import tools.senko.opencord.gateway.dto.MessageReactionAddData
import tools.senko.opencord.gateway.dto.MessageReactionRemoveAllData
import tools.senko.opencord.gateway.dto.MessageReactionRemoveData
import tools.senko.opencord.gateway.dto.MessageReactionRemoveEmojiData
import tools.senko.opencord.gateway.dto.MessagePollVoteData

data class MessageReactionAddEvent(
    val data: MessageReactionAddData
) : Event

data class MessageReactionRemoveEvent(
    val data: MessageReactionRemoveData
) : Event

/** A vote added ([added]) or removed on a poll */
data class MessagePollVoteEvent(
    val data: MessagePollVoteData,
    val added: Boolean,
) : Event

data class MessageReactionRemoveEmojiEvent(
    val data: MessageReactionRemoveEmojiData,
) : Event

data class MessageReactionRemoveAllEvent(
    val data: MessageReactionRemoveAllData,
) : Event
