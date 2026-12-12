package tools.senko.opencord.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import tools.senko.opencord.R
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.MessageCreateEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.rest.models.message.ApiMessage
import tools.senko.opencord.store.ChannelStore
import tools.senko.opencord.store.CurrentUserStore
import tools.senko.opencord.store.GuildSettingsStore
import tools.senko.opencord.store.GuildStore
import tools.senko.opencord.store.PermissionStore
import tools.senko.opencord.store.PrivateChannelStore
import tools.senko.opencord.store.UnreadStore
import tools.senko.opencord.ui.LinkActivity
import tools.senko.opencord.util.SimpleAstParser
import tools.senko.opencord.util.MessageRenderContext
import tools.senko.simpleast.render

/**
 * Posts a notification for new messages that should notify (see [NotificationRules]): one per
 * channel, with the latest few messages, a reply box and "Mark as read". Works whenever the
 * gateway is connected: while the app is open, or in the background with [NotificationService].
 * Without one, [NotificationCheckWorker] finds new messages itself and shows them through
 * [showPolled]; for that, this keeps what the check needs in [NotificationPrefs].
 */
class MessageNotifier(
    private val context: Context,
    gateway: DiscordGateway,
    private val currentUserStore: CurrentUserStore,
    private val permissionStore: PermissionStore,
    private val channelStore: ChannelStore,
    private val privateChannelStore: PrivateChannelStore,
    private val guildStore: GuildStore,
    private val guildSettings: GuildSettingsStore,
    private val unreadStore: UnreadStore,
    private val prefs: NotificationPrefs,
    private val parser: SimpleAstParser,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val manager = NotificationManagerCompat.from(context)

    /** The messages shown in each channel's notification, oldest first */
    private val shown = mutableMapOf<Long, MutableList<NotificationCompat.MessagingStyle.Message>>()
    private val lastNotified = mutableMapOf<Long, Long>()

    /** When the gateway last delivered anything: messages before then were seen live */
    @Volatile
    private var lastLiveAt = 0L

    init {
        createChannels(context)

        gateway.onEvent<MessageCreateEvent> { event ->
            if (prefs.settings.value.enabled) notifyIfNeeded(event.data)
        }

        scope.launch {
            gateway.events.collect { lastLiveAt = System.currentTimeMillis() }
        }
        // Written now and then rather than per event; also when the app is left, since the
        // connection may go soon after
        scope.launch {
            while (true) {
                delay(SEEN_FLUSH_MS)
                flushSeen()
            }
        }
        scope.launch {
            AppVisibility.foreground.drop(1).filter { !it }.collect { flushSeen() }
        }
        // Also when the connection ends, so the periodic check starts right where it stopped
        scope.launch {
            gateway.state.filter { !it.active }.collect { flushSeen() }
        }

        // What the periodic check needs while there's no gateway to ask
        scope.launch {
            currentUserStore.observeCurrentUser().collect {
                prefs.me = NotificationPrefs.Me(it.id, it.displayName)
            }
        }
        @OptIn(kotlinx.coroutines.FlowPreview::class)
        scope.launch {
            guildSettings.settings
                .filter { it.isNotEmpty() }
                .debounce(SETTINGS_SAVE_DELAY_MS)
                .collect { prefs.guildSettings = it }
        }

        // Read here or on another device: the notification goes away
        unreadStore.states.let { states ->
            scope.launch {
                states.collect { all ->
                    for ((channelId, messageId) in synchronized(lastNotified) { lastNotified.toMap() }) {
                        val read = all[channelId]?.lastMessageId ?: continue
                        if (read >= messageId) dismiss(channelId)
                    }
                }
            }
        }
    }

    fun dismiss(channelId: Long) {
        synchronized(lastNotified) {
            lastNotified.remove(channelId)
            shown.remove(channelId)
        }
        manager.cancel(notificationId(channelId))
    }

    /** Messages up to [snowflake] were seen, so the periodic check skips them */
    fun markSeen(snowflake: Long) {
        synchronized(this) {
            if (snowflake > prefs.seenUpTo) prefs.seenUpTo = snowflake
        }
    }

    /** [NotificationPrefs.seenUpTo], counting what the live connection delivered since it was saved */
    fun seenUpTo(): Long {
        flushSeen()
        return prefs.seenUpTo
    }

    private fun flushSeen() {
        val at = lastLiveAt
        if (at != 0L) markSeen(snowflakeAt(at))
    }

    private suspend fun me(): NotificationPrefs.Me? =
        currentUserStore.getCurrentUser()?.let { NotificationPrefs.Me(it.id, it.displayName) } ?: prefs.me

    private suspend fun notifyIfNeeded(message: ApiMessage) {
        val me = me() ?: return
        val channelId = message.channelId.value
        val guildId = message.guildId?.value ?: permissionStore.guildOf(channelId)
        val channel = if (guildId != null) channelStore.fetchChannel(channelId) else null

        val incoming = IncomingMessage(
            authorId = message.author.id.value,
            channelId = channelId,
            parentChannelIds = permissionStore.channelPath(channelId).drop(1),
            guildId = guildId,
            mentionedUserIds = message.mentions.map { it.id.value },
            mentionedRoleIds = message.mentionRoles.map { it.value },
            mentionsEveryone = message.mentionEveryone,
        )
        val notify = NotificationRules.shouldNotify(
            message = incoming,
            myUserId = me.id,
            myRoleIds = guildId?.let { permissionStore.myRoles(it) }.orEmpty(),
            settings = guildSettings.settings.value[guildId ?: 0L],
            guildDefault = guildId?.let { guildSettings.guildDefault(it) } ?: GuildNotificationSettings.Level.All,
            viewingChannelId = AppVisibility.viewingChannelId.takeIf { AppVisibility.inForeground },
            level = prefs.settings.value.level,
        )
        if (!notify || !canPost()) return

        val title = if (guildId == null) {
            privateChannelStore.getChannel(channelId)?.takeIf { it.isGroup }?.name
        } else {
            val guildName = guildStore.fetchGuild(guildId)?.name
            listOfNotNull("#${channel?.name ?: ""}", guildName).joinToString(" • ")
        }
        show(message, guildId, title, me)
    }

    /**
     * Shows a message the periodic check found, which already passed [NotificationRules].
     * [title] is the group or "#channel • server", null for a one-on-one DM.
     */
    suspend fun showPolled(message: ApiMessage, guildId: Long?, title: String?) {
        val me = me() ?: return
        if (!canPost()) return
        show(message, guildId, title, me)
    }

    private suspend fun show(message: ApiMessage, guildId: Long?, title: String?, me: NotificationPrefs.Me) {
        val channelId = message.channelId.value
        val author = message.author.toDomain()
        val text = render(message)

        val person = Person.Builder()
            .setKey(author.id.toString())
            .setName(author.displayName)
            .apply { avatar(author)?.let { setIcon(IconCompat.createWithBitmap(it)) } }
            .build()

        val history = synchronized(lastNotified) {
            lastNotified[channelId] = message.id.value
            shown.getOrPut(channelId) { mutableListOf() }.apply {
                add(NotificationCompat.MessagingStyle.Message(text, message.timestamp.toEpochMilliseconds(), person))
                while (size > MAX_SHOWN) removeAt(0)
            }.toList()
        }

        post(
            channelId = channelId,
            guildId = guildId,
            messageId = message.id.value,
            title = title,
            isDm = guildId == null,
            history = history,
            me = me,
        )
    }

    /** Shows what the user sent with the reply box under the other messages, then tidies up */
    fun addOwnReply(channelId: Long, text: String) {
        scope.launch {
            val me = me() ?: return@launch
            val person = Person.Builder().setKey(me.id.toString()).setName(me.name).build()
            val history = synchronized(lastNotified) {
                shown[channelId]?.apply {
                    add(NotificationCompat.MessagingStyle.Message(text, System.currentTimeMillis(), person))
                }?.toList()
            } ?: return@launch
            post(channelId, permissionStore.guildOf(channelId), lastNotified[channelId] ?: 0L, null,
                isDm = permissionStore.guildOf(channelId) == null, history = history, me = me, silent = true)
        }
    }

    @SuppressLint("MissingPermission")
    private fun post(
        channelId: Long,
        guildId: Long?,
        messageId: Long,
        title: String?,
        isDm: Boolean,
        history: List<NotificationCompat.MessagingStyle.Message>,
        me: NotificationPrefs.Me,
        silent: Boolean = false,
    ) {
        if (!canPost()) return
        val self = Person.Builder().setKey(me.id.toString()).setName(me.name).build()
        val style = NotificationCompat.MessagingStyle(self)
            .setConversationTitle(title)
            .setGroupConversation(!isDm || title != null)
        history.forEach(style::addMessage)

        val link = "https://discord.com/channels/${guildId ?: "@me"}/$channelId/$messageId"
        val open = PendingIntent.getActivity(
            context,
            notificationId(channelId),
            Intent(context, LinkActivity::class.java).setData(link.toUri()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val replyInput = RemoteInput.Builder(NotificationActionReceiver.KEY_REPLY)
            .setLabel(context.getString(R.string.notification_reply))
            .build()
        val reply = NotificationCompat.Action.Builder(
            R.drawable.ic_reply,
            context.getString(R.string.notification_reply),
            NotificationActionReceiver.pendingIntent(context, NotificationActionReceiver.ACTION_REPLY, channelId, messageId, mutable = true),
        ).addRemoteInput(replyInput).setAllowGeneratedReplies(true).build()
        val markRead = NotificationCompat.Action.Builder(
            R.drawable.ic_mark_unread,
            context.getString(R.string.notification_mark_read),
            NotificationActionReceiver.pendingIntent(context, NotificationActionReceiver.ACTION_MARK_READ, channelId, messageId),
        ).build()

        val notification = NotificationCompat.Builder(context, if (isDm) CHANNEL_DMS else CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_discord_logo)
            .setStyle(style)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(silent)
            .setSilent(silent)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .addAction(reply)
            .addAction(markRead)
            .build()
        manager.notify(notificationId(channelId), notification)
    }

    private fun render(message: ApiMessage): String {
        val content = message.content
        if (content.isBlank()) {
            return when {
                message.attachments.isNotEmpty() -> context.getString(R.string.notification_attachment)
                message.embeds.isNotEmpty() -> context.getString(R.string.notification_embed)
                else -> ""
            }
        }
        val names = MessageRenderContext(message.mentions.associate { it.id.value to it.toDomain().displayName })
        return runCatching {
            render(nodes = parser.parse(content, null), renderContext = names).toAnnotatedString().text
        }.getOrDefault(content)
    }

    private suspend fun avatar(user: tools.senko.opencord.domain.user.DomainUser): Bitmap? = withTimeoutOrNull(AVATAR_TIMEOUT_MS) {
        val request = ImageRequest.Builder(context).data(user.avatarUrl).allowHardware(false).build()
        SingletonImageLoader.get(context).execute(request).image?.toBitmap()
    }

    private fun canPost(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    companion object {
        const val CHANNEL_DMS = "messages_dm"
        const val CHANNEL_MESSAGES = "messages_guild"
        const val CHANNEL_CONNECTION = "connection"
        private const val MAX_SHOWN = 6
        private const val AVATAR_TIMEOUT_MS = 3000L
        private const val SEEN_FLUSH_MS = 60_000L
        private const val SETTINGS_SAVE_DELAY_MS = 5_000L
        private const val DISCORD_EPOCH_MS = 1420070400000L

        /** The smallest snowflake made at [epochMillis] */
        fun snowflakeAt(epochMillis: Long): Long = (epochMillis - DISCORD_EPOCH_MS) shl 22

        fun notificationId(channelId: Long) = (channelId xor (channelId ushr 32)).toInt()

        fun createChannels(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.createNotificationChannels(
                listOf(
                    NotificationChannel(CHANNEL_DMS, context.getString(R.string.notification_channel_dms), NotificationManager.IMPORTANCE_HIGH),
                    NotificationChannel(CHANNEL_MESSAGES, context.getString(R.string.notification_channel_messages), NotificationManager.IMPORTANCE_HIGH),
                    NotificationChannel(CHANNEL_CONNECTION, context.getString(R.string.notification_channel_connection), NotificationManager.IMPORTANCE_MIN).apply {
                        setShowBadge(false)
                    },
                ),
            )
        }
    }
}
