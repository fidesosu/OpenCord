package tools.senko.opencord.gateway.event

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import tools.senko.opencord.rest.models.ApiChannel
import tools.senko.opencord.rest.models.ApiSnowflake

/** A thread was created, or the user was added to one */
data class ThreadCreateEvent(
    val data: ApiChannel,
) : Event

data class ThreadUpdateEvent(
    val data: ApiChannel,
) : Event

/** Only the id, guild, parent and type are sent */
data class ThreadDeleteEvent(
    val data: ApiChannel,
) : Event

/** The active threads of some (or all) of a guild's channels, e.g. after gaining access */
data class ThreadListSyncEvent(
    val data: ThreadListSyncData,
) : Event

@Serializable
data class ThreadListSyncData(
    @SerialName("guild_id")
    val guildId: ApiSnowflake,

    /** The parent channels synced; all of the guild's when missing */
    @SerialName("channel_ids")
    val channelIds: List<ApiSnowflake>? = null,

    @SerialName("threads")
    val threads: List<ApiChannel> = emptyList(),
)
