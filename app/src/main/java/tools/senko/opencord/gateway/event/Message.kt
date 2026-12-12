package tools.senko.opencord.gateway.event

import tools.senko.opencord.gateway.dto.MessageAckData
import tools.senko.opencord.gateway.dto.MessageDeleteBulkData
import tools.senko.opencord.gateway.dto.MessageDeleteData
import tools.senko.opencord.rest.models.message.ApiMessage
import tools.senko.opencord.rest.models.message.ApiMessagePartial

data class MessageCreateEvent(
    val data: ApiMessage,
) : Event

data class MessageUpdateEvent(
    val data: ApiMessagePartial,
) : Event

data class MessageDeleteEvent(
    val data: MessageDeleteData,
) : Event

data class MessageDeleteBulkEvent(
    val data: MessageDeleteBulkData,
) : Event

data class MessageAckEvent(
    val data: MessageAckData,
) : Event
