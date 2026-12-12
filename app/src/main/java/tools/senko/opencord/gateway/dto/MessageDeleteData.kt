package tools.senko.opencord.gateway.dto

import tools.senko.opencord.rest.models.ApiSnowflake
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MessageDeleteData(
    @SerialName("id")
    val messageId: ApiSnowflake,

    @SerialName("channel_id")
    val channelId: ApiSnowflake,

    /** Missing for DMs */
    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,
)

/** Several messages deleted at once, as when a moderator purges a channel */
@Serializable
data class MessageDeleteBulkData(
    @SerialName("ids")
    val messageIds: List<ApiSnowflake>,

    @SerialName("channel_id")
    val channelId: ApiSnowflake,

    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,
) {
    /** The same, one message at a time */
    fun split(): List<MessageDeleteData> = messageIds.map {
        MessageDeleteData(messageId = it, channelId = channelId, guildId = guildId)
    }
}
