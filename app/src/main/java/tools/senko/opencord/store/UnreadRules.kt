package tools.senko.opencord.store

import tools.senko.opencord.domain.channel.DomainUnreadState

/** Shared rules for what counts as unread, so the channel list and guild badges agree */
object UnreadRules {
    /** Channel types with their own messages: text, voice (text chat), announcement, stage */
    private val MESSAGE_CHANNEL_TYPES = setOf(0, 2, 5, 13)

    fun countsTowardGuild(channelType: Int) = channelType in MESSAGE_CHANNEL_TYPES

    /**
     * @param floor messages at or before this snowflake never count (the guild join time),
     * for channels the user has never opened and so have no read state
     */
    fun isUnread(lastMessageId: Long?, readState: DomainUnreadState?, floor: Long = 0L): Boolean {
        val last = lastMessageId ?: return false
        return last > maxOf(readState?.lastMessageId ?: 0L, floor)
    }
}
