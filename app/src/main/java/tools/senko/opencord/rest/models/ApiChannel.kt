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

    @SerialName("topic")
    val topic: String? = null,

    /** Threads: whether they're archived or locked */
    @SerialName("thread_metadata")
    val threadMetadata: ApiThreadMetadata? = null,

    /** Threads: messages sent in it (roughly; Discord stops counting deleted ones) */
    @SerialName("message_count")
    val messageCount: Int? = null,

    /** Threads: who started it */
    @SerialName("owner_id")
    val ownerId: ApiSnowflake? = null,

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

@Serializable
data class ApiThreadMetadata(
    @SerialName("archived")
    val archived: Boolean = false,

    @SerialName("locked")
    val locked: Boolean = false,
)

/** Channel types (https://discord.com/developers/docs/resources/channel#channel-object-channel-types) */
object ApiChannelType {
    const val TEXT = 0
    const val DM = 1
    const val VOICE = 2
    const val GROUP_DM = 3
    const val CATEGORY = 4
    const val ANNOUNCEMENT = 5
    const val ANNOUNCEMENT_THREAD = 10
    const val PUBLIC_THREAD = 11
    const val PRIVATE_THREAD = 12
    const val STAGE = 13
    const val DIRECTORY = 14
    const val FORUM = 15
    const val MEDIA = 16

    fun isThread(type: Int) = type == ANNOUNCEMENT_THREAD || type == PUBLIC_THREAD || type == PRIVATE_THREAD
}
