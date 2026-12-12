package tools.senko.opencord.rest.models.user

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import tools.senko.opencord.rest.models.ApiSnowflake

/** GET /users/{id}/profile */
@Serializable
data class ApiUserProfile(
    @SerialName("user")
    val user: ApiUser,

    @SerialName("user_profile")
    val profile: ApiProfileDetails? = null,

    /** The member in the guild asked about */
    @SerialName("guild_member")
    val guildMember: ApiProfileMember? = null,

    @SerialName("guild_member_profile")
    val guildMemberProfile: ApiProfileDetails? = null,

    @SerialName("mutual_guilds")
    val mutualGuilds: List<ApiMutualGuild>? = null,

    @SerialName("mutual_friends_count")
    val mutualFriendsCount: Int? = null,

    /** Discord's badges (staff, HypeSquad, Nitro, active developer...) */
    @SerialName("badges")
    val badges: List<ApiProfileBadge> = emptyList(),

    @SerialName("connected_accounts")
    val connectedAccounts: List<ApiConnectedAccount> = emptyList(),

    /** ISO 8601, for Nitro members */
    @SerialName("premium_since")
    val premiumSince: String? = null,
)

@Serializable
data class ApiProfileDetails(
    @SerialName("bio")
    val bio: String? = null,

    @SerialName("pronouns")
    val pronouns: String? = null,

    @SerialName("banner")
    val banner: String? = null,

    /** RGB */
    @SerialName("accent_color")
    val accentColor: Int? = null,
)

@Serializable
data class ApiProfileMember(
    @SerialName("nick")
    val nick: String? = null,

    @SerialName("roles")
    val roles: List<ApiSnowflake> = emptyList(),

    /** ISO 8601 */
    @SerialName("joined_at")
    val joinedAt: String? = null,

    @SerialName("avatar")
    val avatar: String? = null,
)

@Serializable
data class ApiMutualGuild(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("nick")
    val nick: String? = null,
)

@Serializable
data class ApiProfileBadge(
    @SerialName("id")
    val id: String,

    /** What it is, as Discord words it ("Early Supporter") */
    @SerialName("description")
    val description: String,

    /** An icon hash, under /badge-icons */
    @SerialName("icon")
    val icon: String,

    @SerialName("link")
    val link: String? = null,
)

@Serializable
data class ApiConnectedAccount(
    @SerialName("type")
    val type: String,

    @SerialName("name")
    val name: String,

    @SerialName("verified")
    val verified: Boolean = false,
)
