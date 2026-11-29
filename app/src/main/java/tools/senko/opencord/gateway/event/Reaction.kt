package tools.senko.opencord.gateway.event

import tools.senko.opencord.gateway.dto.MessageReactionAddData
import tools.senko.opencord.gateway.dto.MessageReactionRemoveAllData
import tools.senko.opencord.gateway.dto.MessageReactionRemoveData

data class MessageReactionAddEvent(
    val data: MessageReactionAddData
) : Event

data class MessageReactionRemoveEvent(
    val data: MessageReactionRemoveData
) : Event

data class MessageReactionRemoveAllEvent(
    val data: MessageReactionRemoveAllData,
) : Event
