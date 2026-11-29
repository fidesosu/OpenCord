package tools.senko.opencord.gateway.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import tools.senko.opencord.rest.body.XSuperProperties

@Serializable
data class Identification(
    @SerialName("token")
    val token: String,

    @SerialName("capabilities")
    val capabilities: Int,

    @SerialName("large_threshold")
    val largeThreshold: Int,

    @SerialName("compress")
    val compress: Boolean,

    @SerialName("properties")
    val properties: XSuperProperties,

//    @SerialName("presence")
//    val presence: IdentificationPresence,

    @SerialName("client_state")
    val clientState: IdentificationClientState,
)

@Serializable
data class IdentificationClientState(
    @SerialName("guild_versions")
    val guildHashes: Map<String, String>,

    @SerialName("highest_last_message_id")
    val highestLastMessageId: String,

    @SerialName("read_state_version")
    val readStateVersion: Int,

    @SerialName("user_guild_settings_version")
    val userGuildSettingsVersion: Int,
)

@Serializable
data class IdentificationPresence(
    @SerialName("status")
    val status: String,

    @SerialName("since")
    val since: Int,

    @SerialName("activities")
    val activities: List<String>,

    @SerialName("afk")
    val afk: Boolean,
)
