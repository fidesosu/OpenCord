package tools.senko.opencord.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import tools.senko.opencord.rest.models.ApiChannel
import tools.senko.opencord.rest.models.message.ApiMessage
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.store.GuildSettingsStore
import tools.senko.opencord.store.GuildStore
import java.util.concurrent.TimeUnit

/**
 * The battery-saving way to notify while the app is closed ([BackgroundMode.Periodic]): every
 * 15 minutes or so (WorkManager's shortest interval), asks Discord's REST API for DMs with new
 * messages and for new mentions, without a gateway connection. Server messages that don't
 * mention the user can't be found this way, so "all messages" servers only notify mentions.
 *
 * Everything up to [NotificationPrefs.seenUpTo] was already seen (by the app, the live
 * connection or an earlier run) and is skipped, so nothing notifies twice.
 */
class NotificationCheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params), KoinComponent {
    private val api: DiscordApiService by inject()
    private val prefs: NotificationPrefs by inject()
    private val notifier: MessageNotifier by inject()
    private val guildStore: GuildStore by inject()
    private val guildSettingsStore: GuildSettingsStore by inject()

    override suspend fun doWork(): Result {
        val settings = prefs.settings.value
        if (!settings.enabled || settings.background != BackgroundMode.Periodic) return Result.success()

        val startedAt = System.currentTimeMillis()
        val runStart = MessageNotifier.snowflakeAt(startedAt)
        // A connection is up (the app is open): it notifies by itself
        if (AppVisibility.activityAlive || NotificationService.running) {
            notifier.markSeen(runStart)
            return Result.success()
        }

        val seen = notifier.seenUpTo()
        val me = prefs.me
        if (seen == 0L || me == null) {
            // Nothing to compare against yet: start from now rather than notify old messages
            notifier.markSeen(runStart)
            return Result.success()
        }

        return try {
            val found = findNew(seen, me.id, settings.level)
            for (item in found.sortedBy { it.message.id.value }) {
                notifier.showPolled(item.message, item.guildId, item.title)
            }
            notifier.markSeen(maxOf(runStart, found.maxOfOrNull { it.message.id.value } ?: 0L))
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline or rate limited: the next run looks again from the same point
            Result.retry()
        }
    }

    private class Found(val message: ApiMessage, val guildId: Long?, val title: String?)

    private suspend fun findNew(seen: Long, myId: Long, level: NotificationLevel): List<Found> {
        // Live values if a connection ran in this process, else the ones saved after the last READY
        val guildSettings = guildSettingsStore.settings.value.ifEmpty { prefs.guildSettings }
        val found = mutableListOf<Found>()

        for (channel in api.getPrivateChannels()) {
            val last = channel.lastMessageId?.value ?: continue
            if (last <= seen) continue
            val messages = api.getChannelMessages(channel.id.value, limit = MAX_PER_CHANNEL, after = seen)
            val title = if (channel.type == TYPE_GROUP_DM) groupName(channel) else null
            for (message in messages) {
                val incoming = message.toIncoming(guildId = null, parents = emptyList())
                if (NotificationRules.shouldNotify(incoming, myId, emptyList(), guildSettings[0L],
                        GuildNotificationSettings.Level.All, viewingChannelId = null, level = level)) {
                    found += Found(message, null, title)
                }
            }
        }

        if (level == NotificationLevel.DmsOnly) return found

        val channels = mutableMapOf<Long, ApiChannel?>()
        suspend fun channel(id: Long) = channels.getOrPut(id) { runCatching { api.getChannel(id) }.getOrNull() }

        val mentions = api.getUserMentions(includeRoles = true, includeEveryone = true)
            .filter { it.id.value > seen }
        for (message in mentions) {
            val guildId = message.guildId?.value ?: channel(message.channelId.value)?.guildId?.value ?: continue
            val own = channel(message.channelId.value)
            // A thread, then its channel, then that channel's category
            val parents = buildList {
                var parentId = own?.parentId?.value
                while (parentId != null && size < 2) {
                    add(parentId)
                    parentId = channel(parentId)?.parentId?.value
                }
            }
            // Discord only lists messages that mention the user, so a role mention is one of theirs
            val incoming = message.toIncoming(guildId, parents)
            val notify = NotificationRules.shouldNotify(
                message = incoming,
                myUserId = myId,
                myRoleIds = incoming.mentionedRoleIds,
                settings = guildSettings[guildId],
                guildDefault = GuildNotificationSettings.Level.Mentions,
                viewingChannelId = null,
                level = level,
            )
            if (!notify) continue
            val guildName = guildStore.fetchGuild(guildId)?.name
            val title = listOfNotNull("#${own?.name.orEmpty()}", guildName).joinToString(" • ")
            found += Found(message, guildId, title)
        }
        return found
    }

    private fun groupName(channel: ApiChannel): String? =
        channel.name.ifEmpty { channel.recipients.orEmpty().joinToString(", ") { it.globalName ?: it.username } }
            .ifEmpty { null }

    private fun ApiMessage.toIncoming(guildId: Long?, parents: List<Long>) = IncomingMessage(
        authorId = author.id.value,
        channelId = channelId.value,
        parentChannelIds = parents,
        guildId = guildId,
        mentionedUserIds = mentions.map { it.id.value },
        mentionedRoleIds = mentionRoles.map { it.value },
        mentionsEveryone = mentionEveryone,
    )

    companion object {
        private const val WORK_NAME = "notification_check"
        private const val TYPE_GROUP_DM = 3
        private const val MAX_PER_CHANNEL = 10L

        /** Schedules or cancels the check to match the settings */
        fun sync(context: Context, settings: NotificationSettings) {
            val work = WorkManager.getInstance(context)
            if (settings.enabled && settings.background == BackgroundMode.Periodic) {
                val request = PeriodicWorkRequestBuilder<NotificationCheckWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
                work.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            } else {
                work.cancelUniqueWork(WORK_NAME)
            }
        }
    }
}
