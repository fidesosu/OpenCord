package tools.senko.opencord.notifications

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import tools.senko.opencord.R
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.ui.AppActivity

/**
 * Keeps the gateway connected while the app is closed, so new messages still notify. Opt-in
 * (Settings → Notifications), since it shows an ongoing notification and uses some battery.
 */
class NotificationService : Service() {
    private val gateway: DiscordGateway by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        MessageNotifier.createChannels(this)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, AppActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, MessageNotifier.CHANNEL_CONNECTION)
            .setSmallIcon(R.drawable.ic_discord_logo)
            .setContentTitle(getString(R.string.notification_connected_title))
            .setContentText(getString(R.string.notification_connected_text))
            .setContentIntent(open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)

        running = true
        scope.launch { gateway.connect() }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        // The app's screen keeps its own connection; without it, nothing needs one
        if (!AppVisibility.activityAlive) {
            scope.launch { gateway.disconnect() }.invokeOnCompletion { scope.cancel() }
        } else {
            scope.cancel()
        }
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 1

        @Volatile
        var running = false
            private set

        /** Starts or stops the service to match the setting */
        fun sync(context: Context, enabled: Boolean) {
            val intent = Intent(context, NotificationService::class.java)
            if (enabled) {
                runCatching { context.startForegroundService(intent) }
            } else {
                context.stopService(intent)
            }
        }
    }
}
