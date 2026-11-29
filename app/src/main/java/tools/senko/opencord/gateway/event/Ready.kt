package tools.senko.opencord.gateway.event

import tools.senko.opencord.gateway.dto.Ready

data class ReadyEvent(
    val data: Ready
) : Event
