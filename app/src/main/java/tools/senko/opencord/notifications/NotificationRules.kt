package tools.senko.opencord.notifications

/** A guild's (or the DMs') notification settings, from READY's user_guild_settings */
data class GuildNotificationSettings(
    val muted: Boolean = false,
    /** [Level], or null to use the guild's default */
    val level: Level? = null,
    val suppressEveryone: Boolean = false,
    val suppressRoles: Boolean = false,
    val channels: Map<Long, ChannelNotificationSettings> = emptyMap(),
) {
    enum class Level { All, Mentions, Nothing }
}

data class ChannelNotificationSettings(
    val muted: Boolean = false,
    /** Null to follow the guild */
    val level: GuildNotificationSettings.Level? = null,
)

/** What's known about a new message, for deciding whether it notifies */
data class IncomingMessage(
    val authorId: Long,
    val channelId: Long,
    /** The channel a thread is in, whose settings threads follow */
    val parentChannelId: Long?,
    /** Null for DMs */
    val guildId: Long?,
    val mentionedUserIds: Collection<Long>,
    val mentionedRoleIds: Collection<Long>,
    val mentionsEveryone: Boolean,
)

/** Whether a message should notify, like the official client decides it */
object NotificationRules {
    fun shouldNotify(
        message: IncomingMessage,
        myUserId: Long,
        myRoleIds: Collection<Long>,
        settings: GuildNotificationSettings?,
        /** The guild's own default (all messages or only mentions) */
        guildDefault: GuildNotificationSettings.Level,
        /** The channel the user is looking at right now, if any */
        viewingChannelId: Long?,
    ): Boolean {
        if (message.authorId == myUserId) return false
        if (message.channelId == viewingChannelId) return false

        val channel = settings?.channels?.get(message.channelId)
        val parent = message.parentChannelId?.let { settings?.channels?.get(it) }
        if (settings?.muted == true || channel?.muted == true || parent?.muted == true) return false

        // DMs always notify unless muted
        if (message.guildId == null) return true

        val level = channel?.level ?: parent?.level ?: settings?.level ?: guildDefault
        return when (level) {
            GuildNotificationSettings.Level.All -> true
            GuildNotificationSettings.Level.Nothing -> false
            GuildNotificationSettings.Level.Mentions -> {
                myUserId in message.mentionedUserIds ||
                    (message.mentionsEveryone && settings?.suppressEveryone != true) ||
                    (settings?.suppressRoles != true && message.mentionedRoleIds.any { it in myRoleIds })
            }
        }
    }

    /** Discord's message_notifications number: 0 all, 1 mentions, 2 nothing, 3 inherit */
    fun levelOf(value: Int?): GuildNotificationSettings.Level? = when (value) {
        0 -> GuildNotificationSettings.Level.All
        1 -> GuildNotificationSettings.Level.Mentions
        2 -> GuildNotificationSettings.Level.Nothing
        else -> null
    }
}
