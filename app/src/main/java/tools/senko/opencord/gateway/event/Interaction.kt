package tools.senko.opencord.gateway.event

import tools.senko.opencord.gateway.dto.AutocompleteResponseData
import tools.senko.opencord.gateway.dto.InteractionModalData
import tools.senko.opencord.gateway.dto.InteractionStateData

/** Discord got an interaction this session sent ([Kind.Created]), the bot answered it, or it failed */
data class InteractionStateEvent(
    val data: InteractionStateData,
    val kind: Kind,
) : Event {
    enum class Kind { Created, Succeeded, Failed }
}

data class InteractionModalCreateEvent(
    val data: InteractionModalData,
) : Event

data class AutocompleteResponseEvent(
    val data: AutocompleteResponseData,
) : Event
