package tools.senko.opencord.notifications

import kotlinx.serialization.Serializable

/** A guild's (or the DMs') notification settings, from READY's user_guild_settings */
@Serializable
data class GuildNotificationSettings(
    val muted: Boolean = false,
    /** When a timed mute ends (epoch millis); null mutes until turned back on */
    val muteEndsAt: Long? = null,
    /** [Level], or null to use the guild's default */
    val level: Level? = null,
    val suppressEveryone: Boolean = false,
    val suppressRoles: Boolean = false,
    val channels: Map<Long, ChannelNotificationSettings> = emptyMap(),
) {
    enum class Level { All, Mentions, Nothing }

    fun isMuted(now: Long) = muted && (muteEndsAt == null || muteEndsAt > now)
}

@Serializable
data class ChannelNotificationSettings(
    val muted: Boolean = false,
    val muteEndsAt: Long? = null,
    /** Null to follow the guild */
    val level: GuildNotificationSettings.Level? = null,
) {
    fun isMuted(now: Long) = muted && (muteEndsAt == null || muteEndsAt > now)
}

/** What's known about a new message, for deciding whether it notifies */
data class IncomingMessage(
    val authorId: Long,
    val channelId: Long,
    /** The channels/categories [channelId] is in, nearest first, whose settings it follows */
    val parentChannelIds: List<Long>,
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
        /** The app's own cap on top of Discord's settings */
        level: NotificationLevel = NotificationLevel.Everything,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        if (message.authorId == myUserId) return false
        if (message.channelId == viewingChannelId) return false

        val path = listOf(message.channelId) + message.parentChannelIds
        if (isMuted(settings, path, now)) return false

        // DMs always notify unless muted
        if (message.guildId == null) return true
        if (level == NotificationLevel.DmsOnly) return false

        val guildLevel = path.firstNotNullOfOrNull { settings?.channels?.get(it)?.level } ?: settings?.level ?: guildDefault
        val byGuild = when (guildLevel) {
            GuildNotificationSettings.Level.All -> true
            GuildNotificationSettings.Level.Nothing -> false
            GuildNotificationSettings.Level.Mentions -> mentionsMe(message, myUserId, myRoleIds, settings)
        }
        // The app's setting only ever narrows what the server's settings allow
        return byGuild && (level == NotificationLevel.Everything || mentionsMe(message, myUserId, myRoleIds, settings))
    }

    /**
     * Whether the guild is muted, or any of [channelPath] (a channel, then the channels and
     * category it's in). DMs are channels in the settings with guild id 0.
     */
    fun isMuted(settings: GuildNotificationSettings?, channelPath: List<Long>, now: Long): Boolean =
        settings != null && (settings.isMuted(now) || isChannelMuted(settings, channelPath, now))

    /** Like [isMuted], without the guild's own mute */
    fun isChannelMuted(settings: GuildNotificationSettings?, channelPath: List<Long>, now: Long): Boolean =
        settings != null && channelPath.any { settings.channels[it]?.isMuted(now) == true }

    /**
     * Whether a message mentions the user: directly, through one of their roles or @everyone,
     * unless the guild's settings suppress those. Every DM message counts as one.
     */
    fun mentionsMe(
        message: IncomingMessage,
        myUserId: Long,
        myRoleIds: Collection<Long>,
        settings: GuildNotificationSettings?,
    ): Boolean =
        message.guildId == null ||
            myUserId in message.mentionedUserIds ||
            (message.mentionsEveryone && settings?.suppressEveryone != true) ||
            (settings?.suppressRoles != true && message.mentionedRoleIds.any { it in myRoleIds })

    /** Discord's message_notifications number: 0 all, 1 mentions, 2 nothing, 3 inherit */
    fun levelOf(value: Int?): GuildNotificationSettings.Level? = when (value) {
        0 -> GuildNotificationSettings.Level.All
        1 -> GuildNotificationSettings.Level.Mentions
        2 -> GuildNotificationSettings.Level.Nothing
        else -> null
    }
}
