package tools.senko.opencord.rest.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** GET /invites/{code} */
@Serializable
data class ApiInvite(
    @SerialName("code")
    val code: String,

    @SerialName("guild")
    val guild: ApiInviteGuild? = null,

    @SerialName("channel")
    val channel: ApiInviteChannel? = null,

    @SerialName("approximate_member_count")
    val approximateMemberCount: Int? = null,

    @SerialName("approximate_presence_count")
    val approximatePresenceCount: Int? = null,

    /** 0 a server, 1 a group DM, 2 a friend invite */
    @SerialName("type")
    val type: Int = 0,

    @SerialName("inviter")
    val inviter: tools.senko.opencord.rest.models.user.ApiUser? = null,

    /** ISO 8601, null when it never expires */
    @SerialName("expires_at")
    val expiresAt: String? = null,
)

@Serializable
data class ApiInviteGuild(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("name")
    val name: String,

    @SerialName("icon")
    val icon: String? = null,

    @SerialName("splash")
    val splash: String? = null,

    @SerialName("banner")
    val banner: String? = null,

    @SerialName("description")
    val description: String? = null,

    /** VERIFIED and PARTNERED give the badge next to the name */
    @SerialName("features")
    val features: List<String> = emptyList(),
)

@Serializable
data class ApiInviteChannel(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("name")
    val name: String? = null,

    @SerialName("type")
    val type: Int = 0,
)
