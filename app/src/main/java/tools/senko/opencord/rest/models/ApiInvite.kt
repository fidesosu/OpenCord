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
)

@Serializable
data class ApiInviteGuild(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("name")
    val name: String,

    @SerialName("icon")
    val icon: String? = null,
)

@Serializable
data class ApiInviteChannel(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("name")
    val name: String? = null,
)
