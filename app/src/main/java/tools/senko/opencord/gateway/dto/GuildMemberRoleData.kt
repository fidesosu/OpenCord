package tools.senko.opencord.gateway.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import tools.senko.opencord.rest.models.ApiMemberUserId
import tools.senko.opencord.rest.models.ApiRole
import tools.senko.opencord.rest.models.ApiSnowflake

/** GUILD_ROLE_CREATE and GUILD_ROLE_UPDATE */
@Serializable
data class GuildRoleData(
    @SerialName("guild_id")
    val guildId: ApiSnowflake,

    @SerialName("role")
    val role: ApiRole,
)

@Serializable
data class GuildRoleDeleteData(
    @SerialName("guild_id")
    val guildId: ApiSnowflake,

    @SerialName("role_id")
    val roleId: ApiSnowflake,
)

/** GUILD_MEMBER_UPDATE; only the parts used for permissions */
@Serializable
data class GuildMemberUpdateData(
    @SerialName("guild_id")
    val guildId: ApiSnowflake,

    @SerialName("user")
    val user: ApiMemberUserId,

    @SerialName("roles")
    val roles: List<ApiSnowflake> = emptyList(),
)

@Serializable
data class TypingStartData(
    @SerialName("channel_id")
    val channelId: ApiSnowflake,

    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,

    @SerialName("user_id")
    val userId: ApiSnowflake,

    /** Unix seconds */
    @SerialName("timestamp")
    val timestamp: Long,

    /** Guild channels: the typing member, for their nickname */
    @SerialName("member")
    val member: TypingMember? = null,
)

@Serializable
data class TypingMember(
    @SerialName("nick")
    val nick: String? = null,

    @SerialName("user")
    val user: TypingUser? = null,
)

@Serializable
data class TypingUser(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("username")
    val username: String? = null,

    @SerialName("global_name")
    val globalName: String? = null,
)
