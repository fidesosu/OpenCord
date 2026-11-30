package tools.senko.opencord.store

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.GuildCreateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.event.UserGuildSettingsUpdateEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.notifications.ChannelNotificationSettings
import tools.senko.opencord.notifications.GuildNotificationSettings
import tools.senko.opencord.notifications.NotificationRules
import java.time.OffsetDateTime

/** The user's notification settings per guild (mutes, all messages / mentions only) */
interface GuildSettingsStore {
    /** guild id -> settings; key 0 holds the DMs' */
    val settings: StateFlow<Map<Long, GuildNotificationSettings>>

    /** Each guild's own default: everything, or only mentions */
    fun guildDefault(guildId: Long): GuildNotificationSettings.Level
}

class GuildSettingsStoreImpl(
    gateway: DiscordGateway,
) : GuildSettingsStore {
    private val _settings = MutableStateFlow<Map<Long, GuildNotificationSettings>>(emptyMap())
    override val settings = _settings.asStateFlow()

    private val defaults = java.util.concurrent.ConcurrentHashMap<Long, GuildNotificationSettings.Level>()

    override fun guildDefault(guildId: Long) = defaults[guildId] ?: GuildNotificationSettings.Level.Mentions

    init {
        gateway.onEvent<ReadyEvent> { event ->
            event.data.guilds.forEach { guild ->
                NotificationRules.levelOf(guild.defaultMessageNotifications)?.let { defaults[guild.id.value] = it }
            }
            val entries = (event.data.userGuildSettingsJson as? JsonObject)?.get("entries") as? JsonArray
            _settings.value = entries.orEmpty().mapNotNull { parseEntry(it) }.toMap()
        }
        gateway.onEvent<GuildCreateEvent> { event ->
            NotificationRules.levelOf(event.data.defaultMessageNotifications)?.let { defaults[event.data.id.value] = it }
        }
        gateway.onEvent<UserGuildSettingsUpdateEvent> { event ->
            val (guildId, settings) = parseEntry(event.data) ?: return@onEvent
            _settings.update { it + (guildId to settings) }
        }
    }

    private fun parseEntry(element: JsonElement): Pair<Long, GuildNotificationSettings>? {
        val entry = element as? JsonObject ?: return null
        val guildId = (entry["guild_id"] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L
        val channels = (entry["channel_overrides"] as? JsonArray).orEmpty().mapNotNull { item ->
            val override = item as? JsonObject ?: return@mapNotNull null
            val channelId = (override["channel_id"] as? JsonPrimitive)?.content?.toLongOrNull() ?: return@mapNotNull null
            channelId to ChannelNotificationSettings(
                muted = isMuted(override),
                level = NotificationRules.levelOf(override.int("message_notifications")),
            )
        }.toMap()
        return guildId to GuildNotificationSettings(
            muted = isMuted(entry),
            level = NotificationRules.levelOf(entry.int("message_notifications")),
            suppressEveryone = entry.bool("suppress_everyone"),
            suppressRoles = entry.bool("suppress_roles"),
            channels = channels,
        )
    }

    /** Muted, and not a timed mute that has run out */
    private fun isMuted(obj: JsonObject): Boolean {
        if (!obj.bool("muted")) return false
        val end = ((obj["mute_config"] as? JsonObject)?.get("end_time") as? JsonPrimitive)
            ?.takeIf { it.isString }?.content ?: return true
        return runCatching { OffsetDateTime.parse(end).toInstant().isAfter(java.time.Instant.now()) }.getOrDefault(true)
    }

    private fun JsonObject.bool(key: String) = (this[key] as? JsonPrimitive)?.booleanOrNull ?: false
    private fun JsonObject.int(key: String) = (this[key] as? JsonPrimitive)?.intOrNull
}
