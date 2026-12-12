package tools.senko.opencord.notifications

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.core.net.toUri
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Starts and stops what notifies while the app is closed, to match [NotificationSettings.background] */
object BackgroundNotifications {
    fun apply(context: Context, settings: NotificationSettings) {
        NotificationService.sync(context, settings.enabled && settings.background == BackgroundMode.Live)
        NotificationCheckWorker.sync(context, settings)
    }

    /**
     * Whether the system may stop background work to save battery: the live connection gets
     * cut and periodic checks get put off for hours on many phones unless the app is exempt
     */
    fun isBatteryRestricted(context: Context): Boolean {
        val power = context.getSystemService(PowerManager::class.java) ?: return false
        return !power.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** The system dialog that exempts the app from battery optimisation */
    @SuppressLint("BatteryLife") // The exemption is the point: a messaging app's own connection
    fun batteryExemptionIntent(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri())

    /** The list of apps' battery settings, for phones without the dialog */
    fun batterySettingsIntent(): Intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
}

/**
 * Starts background notifications again after the phone restarts or the app is updated: both
 * end the service and the app isn't opened again by itself. (WorkManager reschedules its own
 * work after a restart, but not after the settings changed in an old version.)
 */
class BootReceiver : BroadcastReceiver(), KoinComponent {
    private val prefs: NotificationPrefs by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        // Starting a special-use foreground service from here is allowed, but some phones refuse
        // it anyway; the next time the app opens starts it then
        runCatching { BackgroundNotifications.apply(context, prefs.settings.value) }
    }
}
