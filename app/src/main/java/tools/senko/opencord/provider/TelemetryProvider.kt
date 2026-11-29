package tools.senko.opencord.provider

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import tools.senko.opencord.BuildConfig
import java.util.Locale
import java.util.UUID

/**
 * What the app tells Discord about itself and the device, the same way the
 * official (React Native) Android client does. Only the Discord version in
 * app/build.gradle.kts needs bumping over time; everything else comes from the
 * device, so it never goes stale.
 */
interface TelemetryProvider {
    val browser: String
    val userAgent: String

    val clientBuildVersion: String
    val clientBuildCode: Int
    val releaseChannel: String

    /** Device codename, e.g. "OP595DL1" */
    val deviceName: String
    val os: String

    /** The SDK level, e.g. "36", which is what the official client sends as os_version */
    val osVersion: String
    val systemLocale: String

    /** Stays the same for this install, like the official client's vendor id */
    val deviceVendorId: String

    /** New on each app launch */
    val clientLaunchId: String
    val clientHeartbeatSessionId: String
}

class DeviceTelemetryProvider(context: Context) : TelemetryProvider {
    override val browser = "Discord Android"
    override val userAgent = "Discord-Android/${BuildConfig.DISCORD_VERSION_CODE};RNA"

    override val clientBuildVersion = BuildConfig.DISCORD_VERSION_NAME
    override val clientBuildCode = BuildConfig.DISCORD_VERSION_CODE
    override val releaseChannel = "googleRelease"

    override val deviceName: String = Build.DEVICE
    override val os = "Android"
    override val osVersion = Build.VERSION.SDK_INT.toString()
    override val systemLocale: String = Locale.getDefault().toLanguageTag()

    override val deviceVendorId: String = run {
        val prefs = context.getSharedPreferences("telemetry", Context.MODE_PRIVATE)
        prefs.getString(VENDOR_ID_KEY, null) ?: UUID.randomUUID().toString().also {
            prefs.edit { putString(VENDOR_ID_KEY, it) }
        }
    }

    override val clientLaunchId = UUID.randomUUID().toString()
    override val clientHeartbeatSessionId = UUID.randomUUID().toString()

    private companion object {
        const val VENDOR_ID_KEY = "device_vendor_id"
    }
}
