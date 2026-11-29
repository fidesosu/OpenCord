package tools.senko.opencord.manager

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import tools.senko.opencord.R

/** The launcher icons, each an activity-alias in the manifest */
enum class AppIcon(
    val alias: String,
    val label: String,
    @ColorRes val background: Int,
    @DrawableRes val foreground: Int,
) {
    Default("icon.Default", "Default", R.color.ic_launcher_background, R.drawable.ic_launcher_foreground),
    Dark("icon.Dark", "Dark", R.color.ic_launcher_background_dark, R.drawable.ic_launcher_foreground_no_shadow),
    Light("icon.Light", "Light", R.color.ic_launcher_background_light, R.drawable.ic_launcher_foreground_light),
}

interface AppIconManager {
    val current: AppIcon
    fun setIcon(icon: AppIcon)
}

class AppIconManagerImpl(
    private val context: Context,
) : AppIconManager {
    private val packageManager get() = context.packageManager

    private fun component(icon: AppIcon) = ComponentName(context.packageName, "${context.packageName}.${icon.alias}")

    override val current: AppIcon
        get() = AppIcon.entries.firstOrNull {
            packageManager.getComponentEnabledSetting(component(it)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: AppIcon.Default // Default is the one enabled in the manifest

    override fun setIcon(icon: AppIcon) {
        // Enable the new one first, so there's never no launcher entry
        packageManager.setComponentEnabledSetting(
            component(icon),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        for (other in AppIcon.entries) {
            if (other == icon) continue
            packageManager.setComponentEnabledSetting(
                component(other),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
