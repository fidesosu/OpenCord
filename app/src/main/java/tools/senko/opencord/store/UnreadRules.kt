package tools.senko.opencord.store

import tools.senko.opencord.domain.channel.DomainUnreadState
import tools.senko.opencord.notifications.GuildNotificationSettings
import tools.senko.opencord.notifications.NotificationRules

/**
 * Shared rules for what counts as unread, so the channel list and guild badges agree.
 * Like the official client: muted channels (or channels in a muted category) don't light up,
 * and a muted guild shows no unread dot; mentions are still counted everywhere.
 */
object UnreadRules {
    /** Channel types with their own messages: text, voice (text chat), announcement, stage */
    private val MESSAGE_CHANNEL_TYPES = setOf(0, 2, 5, 13)

    fun countsTowardGuild(channelType: Int) = channelType in MESSAGE_CHANNEL_TYPES

    /**
     * @param floor messages at or before this snowflake never count (the guild join time),
     * for channels the user has never opened and so have no read state
     */
    fun isUnread(lastMessageId: Long?, readState: DomainUnreadState?, floor: Long = 0L): Boolean =
        isUnreadAfter(lastMessageId, readState?.lastMessageId, floor)

    /** [isUnread] with only the id read up to */
    fun isUnreadAfter(lastMessageId: Long?, readUpTo: Long?, floor: Long = 0L): Boolean {
        val last = lastMessageId ?: return false
        return last > maxOf(readUpTo ?: 0L, floor)
    }

    /** Whether a channel looks unread in the list: unread, and not muted itself or through its category */
    fun showsUnread(
        lastMessageId: Long?,
        readState: DomainUnreadState?,
        settings: GuildNotificationSettings?,
        channelPath: List<Long>,
        now: Long,
        floor: Long = 0L,
    ): Boolean =
        !NotificationRules.isChannelMuted(settings, channelPath, now) && isUnread(lastMessageId, readState, floor)

    data class GuildUnread(val unread: Boolean, val mentions: Int)

    /** A guild's unread dot and mention badge, from the channels the user can see in it */
    fun guildUnread(
        channels: List<PermissionStore.VisibleChannel>,
        states: Map<Long, DomainUnreadState>,
        lastIds: Map<Long, Long>,
        settings: GuildNotificationSettings?,
        now: Long,
        floor: Long = 0L,
    ): GuildUnread {
        val guildMuted = settings?.isMuted(now) == true
        var unread = false
        var mentions = 0
        for (channel in channels) {
            val state = states[channel.id]
            mentions += state?.mentionCount ?: 0
            if (!unread && !guildMuted && countsTowardGuild(channel.type)) {
                unread = showsUnread(lastIds[channel.id], state, settings, listOfNotNull(channel.id, channel.parentId), now, floor)
            }
        }
        return GuildUnread(unread, mentions)
    }
}
