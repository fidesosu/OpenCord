package tools.senko.opencord.gateway.event

import tools.senko.opencord.gateway.dto.GuildDeleteData
import tools.senko.opencord.gateway.dto.GuildEmojisUpdateData
import tools.senko.opencord.gateway.dto.GuildMemberUpdateData
import tools.senko.opencord.gateway.dto.GuildRoleData
import tools.senko.opencord.gateway.dto.GuildRoleDeleteData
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

data class GuildEmojisUpdateEvent(
    val data: GuildEmojisUpdateData
) : Event

data class GuildRoleCreateEvent(
    val data: GuildRoleData
) : Event

data class GuildRoleUpdateEvent(
    val data: GuildRoleData
) : Event

data class GuildRoleDeleteEvent(
    val data: GuildRoleDeleteData
) : Event

data class GuildMemberUpdateEvent(
    val data: GuildMemberUpdateData
) : Event
