package tools.senko.opencord.gateway.event

import kotlinx.serialization.json.JsonObject

/**
 * Changes to a guild's member list (the sidebar), as operations on a grouped list.
 * Kept as JSON: the items are either groups or members and the format shifts often.
 */
data class GuildMemberListUpdateEvent(
    val data: JsonObject,
) : Event
