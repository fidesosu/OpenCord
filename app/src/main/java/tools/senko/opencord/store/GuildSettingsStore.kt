package tools.senko.opencord.store

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.GuildCreateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.event.UserGuildSettingsUpdateEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.notifications.ChannelNotificationSettings
import tools.senko.opencord.notifications.GuildNotificationSettings
import tools.senko.opencord.notifications.GuildNotificationSettings.Level
import tools.senko.opencord.notifications.NotificationRules
import tools.senko.opencord.rest.service.DiscordApiService
import java.time.Instant
import java.time.OffsetDateTime

/** The user's notification settings per guild (mutes, all messages / mentions only) */
interface GuildSettingsStore {
    /** guild id -> settings; key 0 holds the DMs' */
    val settings: StateFlow<Map<Long, GuildNotificationSettings>>

    /** Each guild's own default: everything, or only mentions */
    fun guildDefault(guildId: Long): Level

    /**
     * Mutes or unmutes a guild ([channelId] null) or a channel, for [durationMs] or until
     * turned back on (null). [guildId] is null for DMs. Shown right away; throws if Discord
     * refuses, after putting the old settings back.
     */
    suspend fun setMuted(guildId: Long?, channelId: Long?, muted: Boolean, durationMs: Long? = null)

    /** A guild's or channel's notification level; null makes a channel follow its guild */
    suspend fun setLevel(guildId: Long, channelId: Long?, level: Level?)

    suspend fun setSuppressEveryone(guildId: Long, suppress: Boolean)
    suspend fun setSuppressRoles(guildId: Long, suppress: Boolean)

    /** Forgets the current account's settings, for switching accounts */
    fun clear()
}

class GuildSettingsStoreImpl(
    gateway: DiscordGateway,
    private val api: DiscordApiService,
) : GuildSettingsStore {
    private val _settings = MutableStateFlow<Map<Long, GuildNotificationSettings>>(emptyMap())
    override val settings = _settings.asStateFlow()

    private val defaults = java.util.concurrent.ConcurrentHashMap<Long, Level>()

    override fun guildDefault(guildId: Long) = defaults[guildId] ?: Level.Mentions

    override fun clear() {
        defaults.clear()
        _settings.value = emptyMap()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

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

        // Timed mutes end on their own: lift each one when its time comes, so everything
        // watching the settings (unread badges, the dimmed look) updates then
        scope.launch {
            _settings.collectLatest { all ->
                val now = System.currentTimeMillis()
                val next = all.values.flatMap { guild ->
                    listOfNotNull(guild.muteEndsAt.takeIf { guild.muted }) +
                        guild.channels.values.mapNotNull { it.muteEndsAt.takeIf { _ -> it.muted } }
                }.filter { it > now }.minOrNull() ?: return@collectLatest
                delay(next - now)
                _settings.update { liftEndedMutes(it, System.currentTimeMillis()) }
            }
        }
    }

    private fun liftEndedMutes(all: Map<Long, GuildNotificationSettings>, now: Long) = all.mapValues { (_, guild) ->
        guild.copy(
            muted = guild.isMuted(now),
            channels = guild.channels.mapValues { (_, channel) -> channel.copy(muted = channel.isMuted(now)) },
        )
    }

    override suspend fun setMuted(guildId: Long?, channelId: Long?, muted: Boolean, durationMs: Long?) {
        val endsAt = durationMs?.takeIf { muted }?.let { System.currentTimeMillis() + it }
        val muteFields = buildJsonObject {
            put("muted", muted)
            putJsonObject("mute_config") {
                put("selected_time_window", durationMs?.div(1000) ?: -1)
                put("end_time", endsAt?.let { Instant.ofEpochMilli(it).toString() })
            }
        }
        change(
            guildId = guildId,
            body = if (channelId == null) muteFields else overrides(channelId, muteFields),
        ) { settings ->
            if (channelId == null) {
                settings.copy(muted = muted, muteEndsAt = endsAt)
            } else {
                settings.withChannel(channelId) { it.copy(muted = muted, muteEndsAt = endsAt) }
            }
        }
    }

    override suspend fun setLevel(guildId: Long, channelId: Long?, level: Level?) {
        // 3 means "follow the guild" for a channel
        val number = when (level) {
            Level.All -> 0
            Level.Mentions -> 1
            Level.Nothing -> 2
            null -> 3
        }
        val field = buildJsonObject { put("message_notifications", number) }
        change(guildId, if (channelId == null) field else overrides(channelId, field)) { settings ->
            if (channelId == null) {
                settings.copy(level = level)
            } else {
                settings.withChannel(channelId) { it.copy(level = level) }
            }
        }
    }

    override suspend fun setSuppressEveryone(guildId: Long, suppress: Boolean) =
        change(guildId, buildJsonObject { put("suppress_everyone", suppress) }) { it.copy(suppressEveryone = suppress) }

    override suspend fun setSuppressRoles(guildId: Long, suppress: Boolean) =
        change(guildId, buildJsonObject { put("suppress_roles", suppress) }) { it.copy(suppressRoles = suppress) }

    private fun overrides(channelId: Long, fields: JsonObject) = buildJsonObject {
        put("channel_overrides", buildJsonObject { put(channelId.toString(), fields) })
    }

    private fun GuildNotificationSettings.withChannel(
        channelId: Long,
        transform: (ChannelNotificationSettings) -> ChannelNotificationSettings,
    ) = copy(channels = channels + (channelId to transform(channels[channelId] ?: ChannelNotificationSettings())))

    /** Applies [optimistic] right away, sends [body], and keeps what Discord answers with */
    private suspend fun change(
        guildId: Long?,
        body: JsonObject,
        optimistic: (GuildNotificationSettings) -> GuildNotificationSettings,
    ) {
        val key = guildId ?: 0L
        val before = _settings.value[key]
        _settings.update { it + (key to optimistic(before ?: GuildNotificationSettings())) }
        try {
            val response = api.updateGuildSettings(guildId, body)
            parseEntry(response)?.let { (_, settings) -> _settings.update { it + (key to settings) } }
        } catch (e: Exception) {
            _settings.update { if (before == null) it - key else it + (key to before) }
            throw e
        }
    }

    private fun parseEntry(element: JsonElement): Pair<Long, GuildNotificationSettings>? {
        val entry = element as? JsonObject ?: return null
        val guildId = (entry["guild_id"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.toLongOrNull() ?: 0L
        val channels = when (val raw = entry["channel_overrides"]) {
            // An array in READY and gateway events, an object keyed by channel id in REST answers
            is JsonArray -> raw.mapNotNull { it as? JsonObject }
            is JsonObject -> raw.values.mapNotNull { it as? JsonObject }
            else -> emptyList()
        }.mapNotNull { override ->
            val channelId = (override["channel_id"] as? JsonPrimitive)?.content?.toLongOrNull() ?: return@mapNotNull null
            channelId to ChannelNotificationSettings(
                muted = override.bool("muted"),
                muteEndsAt = muteEnd(override),
                level = NotificationRules.levelOf(override.int("message_notifications")),
            )
        }.toMap()
        return guildId to GuildNotificationSettings(
            muted = entry.bool("muted"),
            muteEndsAt = muteEnd(entry),
            level = NotificationRules.levelOf(entry.int("message_notifications")),
            suppressEveryone = entry.bool("suppress_everyone"),
            suppressRoles = entry.bool("suppress_roles"),
            channels = channels,
        )
    }

    /** When a timed mute ends; null for a mute until turned back on */
    private fun muteEnd(obj: JsonObject): Long? {
        val end = ((obj["mute_config"] as? JsonObject)?.get("end_time") as? JsonPrimitive)
            ?.takeIf { it.isString }?.content ?: return null
        return runCatching { OffsetDateTime.parse(end).toInstant().toEpochMilli() }.getOrNull()
    }

    private fun JsonObject.bool(key: String) = (this[key] as? JsonPrimitive)?.booleanOrNull ?: false
    private fun JsonObject.int(key: String) = (this[key] as? JsonPrimitive)?.intOrNull
}
