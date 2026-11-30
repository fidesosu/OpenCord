package tools.senko.opencord.notifications

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationSettings(
    /** Notify about messages at all */
    val enabled: Boolean = true,
    /**
     * Keep the connection to Discord while the app is closed, so messages still notify. Discord
     * only sends push notifications to its own app, so this is how OpenCord gets them; it costs
     * some battery and shows an ongoing notification.
     */
    val background: Boolean = false,
)

class NotificationPrefs(private val prefs: SharedPreferences) {
    private val _settings = MutableStateFlow(
        NotificationSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            background = prefs.getBoolean(KEY_BACKGROUND, false),
        ),
    )
    val settings: StateFlow<NotificationSettings> = _settings.asStateFlow()

    fun update(transform: (NotificationSettings) -> NotificationSettings) {
        val new = transform(_settings.value)
        _settings.value = new
        prefs.edit {
            putBoolean(KEY_ENABLED, new.enabled)
            putBoolean(KEY_BACKGROUND, new.background)
        }
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_BACKGROUND = "background"
    }
}

/** Whether the app is on screen, and which channel is open in it (set by AppActivity) */
object AppVisibility {
    @Volatile
    var inForeground: Boolean = false

    @Volatile
    var viewingChannelId: Long? = null

    /** An AppActivity exists (it owns a connection to Discord while it does) */
    @Volatile
    var activityAlive: Boolean = false
}
