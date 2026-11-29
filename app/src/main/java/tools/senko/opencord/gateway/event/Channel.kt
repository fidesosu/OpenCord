package tools.senko.opencord.gateway.event

import tools.senko.opencord.rest.models.ApiChannel

data class ChannelCreateEvent(
    val data: ApiChannel,
) : Event

data class ChannelUpdateEvent(
    val data: ApiChannel,
) : Event

data class ChannelDeleteEvent(
    val data: ApiChannel,
) : Event
