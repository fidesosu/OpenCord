package tools.senko.opencord.gateway.dto

import kotlinx.serialization.json.JsonElement
import tools.senko.opencord.rest.models.ApiChannel
import tools.senko.opencord.rest.models.ApiGuild
import tools.senko.opencord.rest.models.ApiMemberRoles
import tools.senko.opencord.rest.models.user.ApiUser
import tools.senko.opencord.rest.models.user.settings.ApiUserSettings
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Ready(
    @SerialName("user")
    val user: ApiUser,

    @SerialName("guilds")
    val guilds: List<ApiGuild>,

    /** DMs and group DMs */
    @SerialName("private_channels")
    val privateChannels: List<ApiChannel> = emptyList(),

    /** The users referred to by id elsewhere in READY (DEDUPLICATE_USER_OBJECTS) */
    @SerialName("users")
    val users: List<ApiUser> = emptyList(),

    @SerialName("sessions")
    val sessions: List<SessionData>,

    @SerialName("session_id")
    val sessionId: String,

    @SerialName("resume_gateway_url")
    val resumeGatewayUrl: String? = null,

    @SerialName("user_settings")
    val userSettings: ApiUserSettings,

    /** The current user's member in each guild, in the same order as [guilds] */
    @SerialName("merged_members")
    val mergedMembers: List<List<ApiMemberRoles>> = emptyList(),

    @SerialName("read_state")
    val readState: ReadState,

    /**
     * Kept as raw JSON and read item by item (see [presences]), so that an odd presence or
     * relationship can't make all of READY fail to decode
     */
    @SerialName("merged_presences")
    val mergedPresencesJson: JsonElement? = null,

    @SerialName("relationships")
    val relationshipsJson: JsonElement? = null,

    /** Per-guild notification settings, read by GuildSettingsStore */
    @SerialName("user_guild_settings")
    val userGuildSettingsJson: JsonElement? = null,

    @SerialName("auth_token")
    val newAuthToken: String? = null,
)

@Serializable
data class ReadState(
    val version: Int,
    val partial: Boolean,
    val entries: List<ReadStateEntry>
)

@Serializable
data class ReadStateEntry(
    @SerialName("id")
    val channelId: Long,

    /** 0 = channel; other types (guild events, notification center) reuse [channelId] for other ids */
    @SerialName("read_state_type")
    val readStateType: Int = 0,

    @SerialName("mention_count")
    val mentionCount: Int = 0,

    @SerialName("last_pin_timestamp")
    val lastPinTimestamp: Instant? = null,

    @SerialName("last_message_id")
    val lastMessageId: Long = 0,
)
