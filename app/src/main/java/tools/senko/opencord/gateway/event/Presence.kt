package tools.senko.opencord.gateway.event

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import tools.senko.opencord.rest.models.ApiSnowflake
import tools.senko.opencord.rest.models.activity.ApiActivity
import tools.senko.opencord.rest.models.user.ApiUser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import tools.senko.opencord.gateway.dto.Ready

/** Someone's status or activities changed */
data class PresenceUpdateEvent(
    val data: ApiPresence,
) : Event

@Serializable
data class ApiPresenceUser(
    @SerialName("id")
    val id: ApiSnowflake,
)

@Serializable
data class ApiPresence(
    /** PRESENCE_UPDATE: a partial user */
    @SerialName("user")
    val user: ApiPresenceUser? = null,

    /** READY's merged presences: just the id */
    @SerialName("user_id")
    val userId: ApiSnowflake? = null,

    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,

    /** online, idle, dnd or offline */
    @SerialName("status")
    val status: String = "offline",

    @SerialName("activities")
    val activities: List<ApiActivity> = emptyList(),
) {
    val id: Long? get() = userId?.value ?: user?.id?.value
}

/** A friend, a friend request, or a block */
@Serializable
data class ApiRelationship(
    /** The other user's id */
    @SerialName("id")
    val id: ApiSnowflake,

    /** 1 friend, 2 blocked, 3 incoming request, 4 outgoing request */
    @SerialName("type")
    val type: Int,

    @SerialName("user")
    val user: ApiUser? = null,

    /** READY (DEDUPLICATE_USER_OBJECTS): the user is in READY's users */
    @SerialName("user_id")
    val userId: ApiSnowflake? = null,

    @SerialName("nickname")
    val nickname: String? = null,
)

data class RelationshipAddEvent(
    val data: ApiRelationship,
) : Event

data class RelationshipRemoveEvent(
    val data: ApiRelationship,
) : Event

data class RelationshipUpdateEvent(
    val data: ApiRelationship,
) : Event

private val lenientJson = Json { ignoreUnknownKeys = true }

/** Decodes each item on its own, leaving out the ones that fail */
private inline fun <reified T> JsonElement?.decodeEach(): List<T> =
    (this as? JsonArray).orEmpty().mapNotNull { runCatching { lenientJson.decodeFromJsonElement<T>(it) }.getOrNull() }

/** READY's presences: friends' and every guild's */
val Ready.presences: List<ApiPresence>
    get() {
        val merged = mergedPresencesJson as? JsonObject ?: return emptyList()
        val guilds = (merged["guilds"] as? JsonArray).orEmpty().flatMap { it.decodeEach<ApiPresence>() }
        return merged["friends"].decodeEach<ApiPresence>() + guilds
    }

val Ready.relationships: List<ApiRelationship>
    get() = relationshipsJson.decodeEach()

/** The user changed a guild's notification settings (see GuildSettingsStore) */
data class UserGuildSettingsUpdateEvent(
    val data: JsonElement,
) : Event
