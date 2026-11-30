package tools.senko.opencord.rest.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiGuild(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("name")
    val name: String,

    @SerialName("icon")
    val icon: String?,

    @SerialName("banner")
    val banner: String? = null,

    /** 0: all messages notify by default, 1: only mentions */
    @SerialName("default_message_notifications")
    val defaultMessageNotifications: Int? = null,

    @SerialName("premium_tier")
    val premiumTier: Int,

    @SerialName("premium_subscription_count")
    val premiumSubscriptionCount: Int? = null,

    @SerialName("channels")
    val channels: List<ApiChannel>? = null,

    /** Active threads the current user is in */
    @SerialName("threads")
    val threads: List<ApiChannel>? = null,

    @SerialName("emojis")
    val emojis: List<tools.senko.opencord.rest.models.emoji.ApiGuildEmoji>? = null,

    @SerialName("roles")
    val roles: List<ApiRole>? = null,

    @SerialName("owner_id")
    val ownerId: ApiSnowflake? = null,

    /** GUILD_CREATE: includes at least the current user's member */
    @SerialName("members")
    val members: List<ApiMemberRoles>? = null,
)

/** Just the parts of a member needed for permissions */
@Serializable
data class ApiMemberRoles(
    @SerialName("user")
    val user: ApiMemberUserId? = null,

    /** READY's merged_members give the id directly */
    @SerialName("user_id")
    val userId: ApiSnowflake? = null,

    /** Active threads the current user is in */
    @SerialName("threads")
    val threads: List<ApiChannel>? = null,

    @SerialName("roles")
    val roles: List<ApiSnowflake> = emptyList(),

    /** ISO 8601 */
    @SerialName("joined_at")
    val joinedAt: String? = null,
) {
    val id: Long? get() = userId?.value ?: user?.id?.value
}

@Serializable
data class ApiMemberUserId(
    @SerialName("id")
    val id: ApiSnowflake,
)
