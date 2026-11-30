package tools.senko.opencord.manager

import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { System, Light, Dark }

/** How the app looks; read by OpenCordTheme */
@Immutable
data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    /** Colors from the wallpaper (Android 12+) instead of OpenCord's own */
    val dynamicColor: Boolean = true,
    /** Black backgrounds in dark mode, for OLED screens */
    val pureBlack: Boolean = false,
)

interface AppearanceManager {
    val settings: StateFlow<AppearanceSettings>
    fun update(transform: (AppearanceSettings) -> AppearanceSettings)
}

class AppearanceManagerImpl(
    private val prefs: SharedPreferences,
) : AppearanceManager {
    private val _settings = MutableStateFlow(load())
    override val settings = _settings.asStateFlow()

    private fun load() = AppearanceSettings(
        themeMode = prefs.getString(KEY_THEME_MODE, null)
            ?.let { name -> ThemeMode.entries.find { it.name == name } }
            ?: ThemeMode.System,
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, true),
        pureBlack = prefs.getBoolean(KEY_PURE_BLACK, false),
    )

    override fun update(transform: (AppearanceSettings) -> AppearanceSettings) {
        val new = transform(_settings.value)
        _settings.value = new
        prefs.edit {
            putString(KEY_THEME_MODE, new.themeMode.name)
            putBoolean(KEY_DYNAMIC_COLOR, new.dynamicColor)
            putBoolean(KEY_PURE_BLACK, new.pureBlack)
        }
    }

    private companion object {
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_PURE_BLACK = "pure_black"
    }
}
