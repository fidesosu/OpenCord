package tools.senko.opencord.gateway.event

import tools.senko.opencord.gateway.dto.ReplaceSessionsData

data class SessionsReplaceEvent(
    val data: ReplaceSessionsData,
) : Event
