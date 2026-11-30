package tools.senko.opencord.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import tools.senko.opencord.rest.body.MessageBody
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.store.UnreadStore

/** The reply box and "Mark as read" on message notifications */
class NotificationActionReceiver : BroadcastReceiver(), KoinComponent {
    private val api: DiscordApiService by inject()
    private val unreadStore: UnreadStore by inject()
    private val notifier: MessageNotifier by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val channelId = intent.getLongExtra(EXTRA_CHANNEL, 0L).takeIf { it != 0L } ?: return
        val messageId = intent.getLongExtra(EXTRA_MESSAGE, 0L)
        val pending = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_REPLY -> {
                        val text = RemoteInput.getResultsFromIntent(intent)
                            ?.getCharSequence(KEY_REPLY)?.toString()?.trim()
                        if (!text.isNullOrEmpty()) {
                            api.postChannelMessage(channelId, MessageBody(content = text))
                            notifier.addOwnReply(channelId, text)
                        }
                    }
                    ACTION_MARK_READ -> {
                        unreadStore.ack(channelId, messageId)
                        notifier.dismiss(channelId)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_REPLY = "tools.senko.opencord.REPLY"
        const val ACTION_MARK_READ = "tools.senko.opencord.MARK_READ"
        const val KEY_REPLY = "reply"
        private const val EXTRA_CHANNEL = "channel_id"
        private const val EXTRA_MESSAGE = "message_id"

        fun pendingIntent(
            context: Context,
            action: String,
            channelId: Long,
            messageId: Long,
            /** Reply intents must be mutable, so the system can add the typed text */
            mutable: Boolean = false,
        ): PendingIntent {
            val intent = Intent(context, NotificationActionReceiver::class.java)
                .setAction(action)
                .putExtra(EXTRA_CHANNEL, channelId)
                .putExtra(EXTRA_MESSAGE, messageId)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (mutable) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE)
            return PendingIntent.getBroadcast(
                context,
                (action.hashCode() * 31) + MessageNotifier.notificationId(channelId),
                intent,
                flags,
            )
        }
    }
}
