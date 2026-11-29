package tools.senko.opencord.gateway.event

import tools.senko.opencord.gateway.dto.GuildDeleteData
import tools.senko.opencord.rest.models.ApiGuild

data class GuildCreateEvent(
    val data: ApiGuild
) : Event

data class GuildUpdateEvent(
    val data: ApiGuild
) : Event

data class GuildDeleteEvent(
    val data: GuildDeleteData
) : Event
