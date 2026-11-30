package tools.senko.opencord.gateway.event

import tools.senko.opencord.gateway.dto.TypingStartData

data class TypingStartEvent(
    val data: TypingStartData
) : Event
