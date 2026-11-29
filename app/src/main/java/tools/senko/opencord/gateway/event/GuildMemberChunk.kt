package tools.senko.opencord.gateway.event

import tools.senko.opencord.rest.models.ApiGuildMemberChunk

data class GuildMemberChunkEvent(
    val data: ApiGuildMemberChunk
) : Event

