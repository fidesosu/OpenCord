package tools.senko.opencord.notifications

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/** How notifications arrive while the app is closed */
enum class BackgroundMode {
    /** Only while the app is open */
    Off,

    /**
     * A connection to Discord kept open by [NotificationService]. Discord only sends push
     * notifications to its own app, so this is the only way to get them right away; it costs
     * some battery and shows an ongoing notification.
     */
    Live,

    /** [NotificationCheckWorker] looks for new DMs and mentions every 15 minutes or so */
    Periodic,
}

/** Which messages notify at all, on top of Discord's per-server settings */
enum class NotificationLevel {
    /** Whatever each server's settings say (all messages or mentions) */
    Everything,
    MentionsAndDms,
    DmsOnly,
}

data class NotificationSettings(
    /** Notify about messages at all */
    val enabled: Boolean = true,
    val background: BackgroundMode = BackgroundMode.Off,
    val level: NotificationLevel = NotificationLevel.Everything,
)

/**
 * The notification settings, and what the periodic check needs to remember between runs without
 * a gateway: who the user is, how far messages were already seen, and the mute settings.
 */
class NotificationPrefs(private val prefs: SharedPreferences) {
    private val _settings = MutableStateFlow(
        NotificationSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            background = prefs.getString(KEY_MODE, null)
                ?.let { name -> BackgroundMode.entries.find { it.name == name } }
                // Before the mode, there was only the always-connected switch
                ?: if (prefs.getBoolean(KEY_BACKGROUND, false)) BackgroundMode.Live else BackgroundMode.Off,
            level = prefs.getString(KEY_LEVEL, null)
                ?.let { name -> NotificationLevel.entries.find { it.name == name } }
                ?: NotificationLevel.Everything,
        ),
    )
    val settings: StateFlow<NotificationSettings> = _settings.asStateFlow()

    fun update(transform: (NotificationSettings) -> NotificationSettings) {
        val new = transform(_settings.value)
        _settings.value = new
        prefs.edit {
            putBoolean(KEY_ENABLED, new.enabled)
            putString(KEY_MODE, new.background.name)
            putString(KEY_LEVEL, new.level.name)
            remove(KEY_BACKGROUND)
        }
    }

    /** The signed-in user, as last seen by the gateway */
    data class Me(val id: Long, val name: String)

    var me: Me?
        get() {
            val id = prefs.getLong(KEY_ME_ID, 0L).takeIf { it != 0L } ?: return null
            return Me(id, prefs.getString(KEY_ME_NAME, null).orEmpty())
        }
        set(value) = prefs.edit {
            if (value == null) {
                remove(KEY_ME_ID)
                remove(KEY_ME_NAME)
            } else {
                putLong(KEY_ME_ID, value.id)
                putString(KEY_ME_NAME, value.name)
            }
        }

    /**
     * A snowflake: messages up to it were already seen by a live connection or the periodic
     * check, so the check doesn't notify them (again). 0 before anything was seen.
     */
    var seenUpTo: Long
        get() = prefs.getLong(KEY_SEEN_UP_TO, 0L)
        set(value) = prefs.edit { putLong(KEY_SEEN_UP_TO, value) }

    /** The mute and level settings from the last READY, for deciding without a gateway */
    var guildSettings: Map<Long, GuildNotificationSettings>
        get() = prefs.getString(KEY_GUILD_SETTINGS, null)
            ?.let { runCatching { json.decodeFromString<Map<Long, GuildNotificationSettings>>(it) }.getOrNull() }
            .orEmpty()
        set(value) = prefs.edit { putString(KEY_GUILD_SETTINGS, json.encodeToString(value)) }

    /** Forgets the account-specific parts, for switching or removing accounts */
    fun clearAccountState() = prefs.edit {
        remove(KEY_ME_ID)
        remove(KEY_ME_NAME)
        remove(KEY_SEEN_UP_TO)
        remove(KEY_GUILD_SETTINGS)
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }

        const val KEY_ENABLED = "enabled"
        /** The old always-connected switch, read once to migrate it */
        const val KEY_BACKGROUND = "background"
        const val KEY_MODE = "background_mode"
        const val KEY_LEVEL = "level"
        const val KEY_ME_ID = "me_id"
        const val KEY_ME_NAME = "me_name"
        const val KEY_SEEN_UP_TO = "seen_up_to"
        const val KEY_GUILD_SETTINGS = "guild_settings"
    }
}

/** Whether the app is on screen, and which channel is open in it (set by AppActivity) */
object AppVisibility {
    private val _foreground = MutableStateFlow(false)

    /** [inForeground], to react to the app going to and coming back from the background */
    val foreground: StateFlow<Boolean> = _foreground.asStateFlow()

    var inForeground: Boolean
        get() = _foreground.value
        set(value) {
            _foreground.value = value
        }

    @Volatile
    var viewingChannelId: Long? = null

    /** An AppActivity exists (it owns a connection to Discord while it does) */
    @Volatile
    var activityAlive: Boolean = false
}
