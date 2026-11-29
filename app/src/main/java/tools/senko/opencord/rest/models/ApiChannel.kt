package tools.senko.opencord.rest.models

import kotlinx.serialization.SerialName
import tools.senko.opencord.rest.models.user.ApiUser
import kotlinx.serialization.Serializable

@Serializable
data class ApiChannel(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,

    /** Empty for DMs, which take their name from the recipients */
    @SerialName("name")
    val name: String = "",

    @SerialName("type")
    val type: Int,

    @SerialName("position")
    val position: Int = 0,

    @SerialName("parent_id")
    val parentId: ApiSnowflake? = null,

    @SerialName("nsfw")
    val nsfw: Boolean = false,

    @SerialName("last_message_id")
    val lastMessageId: ApiSnowflake? = null,

    /** DMs and group DMs, when sent with full user objects (CHANNEL_CREATE) */
    @SerialName("recipients")
    val recipients: List<ApiUser>? = null,

    /** DMs and group DMs in READY, whose users are listed once in READY's "users" */
    @SerialName("recipient_ids")
    val recipientIds: List<ApiSnowflake>? = null,

    /** Group DM icon hash */
    @SerialName("icon")
    val icon: String? = null,
)
