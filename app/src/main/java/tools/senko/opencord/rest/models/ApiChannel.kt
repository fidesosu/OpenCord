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

    /** Guild channels: per-role and per-member permission changes */
    @SerialName("permission_overwrites")
    val permissionOverwrites: List<ApiPermissionOverwrite>? = null,
)

@Serializable
data class ApiPermissionOverwrite(
    /** A role id, or a user id for member overwrites; the guild id is @everyone */
    @SerialName("id")
    val id: ApiSnowflake,

    /** 0 = role, 1 = member */
    @SerialName("type")
    val type: Int,

    @SerialName("allow")
    val allow: ApiPermissions = ApiPermissions(0),

    @SerialName("deny")
    val deny: ApiPermissions = ApiPermissions(0),
)
