package tools.senko.opencord.store

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tools.senko.opencord.domain.channel.DomainUnreadState
import tools.senko.opencord.notifications.ChannelNotificationSettings
import tools.senko.opencord.notifications.GuildNotificationSettings

class UnreadRulesTest {
    private val category = 7L
    private val general = PermissionStore.VisibleChannel(100, type = 0, parentId = category)
    private val memes = PermissionStore.VisibleChannel(101, type = 0, parentId = null)
    private val forum = PermissionStore.VisibleChannel(102, type = 15, parentId = null)
    private val categoryItself = PermissionStore.VisibleChannel(category, type = 4, parentId = null)

    /** Read up to 10, newest message 20: unread */
    private val unread = mapOf(100L to 20L, 101L to 20L)
    private val readStates = mapOf(
        100L to DomainUnreadState(100, 0, 10),
        101L to DomainUnreadState(101, 0, 10),
    )

    private fun summary(
        settings: GuildNotificationSettings?,
        channels: List<PermissionStore.VisibleChannel> = listOf(general),
        states: Map<Long, DomainUnreadState> = readStates,
        now: Long = 0,
    ) = UnreadRules.guildUnread(channels, states, unread, settings, now)

    private fun mutedChannels(vararg ids: Long, endsAt: Long? = null) = GuildNotificationSettings(
        channels = ids.associateWith { ChannelNotificationSettings(muted = true, muteEndsAt = endsAt) },
    )

    @Test
    fun unreadChannelLightsUpTheGuild() {
        assertTrue(summary(null).unread)
    }

    @Test
    fun readChannelDoesNot() {
        val read = mapOf(100L to DomainUnreadState(100, 0, 20))
        assertFalse(summary(null, states = read).unread)
    }

    @Test
    fun mutedGuildShowsNoDotButKeepsMentions() {
        val states = mapOf(100L to DomainUnreadState(100, 3, 10))
        val result = summary(GuildNotificationSettings(muted = true), states = states)
        assertEquals(UnreadRules.GuildUnread(unread = false, mentions = 3), result)
    }

    @Test
    fun mutedChannelDoesNotLightUpTheGuild() {
        assertFalse(summary(mutedChannels(100)).unread)
        // Another unread channel still does
        assertTrue(summary(mutedChannels(100), channels = listOf(general, memes)).unread)
    }

    @Test
    fun mutedCategoryMutesItsChannels() {
        assertFalse(summary(mutedChannels(category), channels = listOf(categoryItself, general)).unread)
        assertTrue(UnreadRules.showsUnread(20, readStates[101], mutedChannels(category), listOf(101L), now = 0))
        assertFalse(UnreadRules.showsUnread(20, readStates[100], mutedChannels(category), listOf(100L, category), now = 0))
    }

    @Test
    fun timedMuteEnds() {
        val settings = mutedChannels(100, endsAt = 1_000)
        assertFalse(summary(settings, now = 500).unread)
        assertTrue(summary(settings, now = 2_000).unread)
    }

    @Test
    fun mentionsInMutedChannelsStillCount() {
        val states = mapOf(100L to DomainUnreadState(100, 2, 10))
        assertEquals(2, summary(mutedChannels(100), states = states).mentions)
    }

    @Test
    fun forumsDoNotLightUpTheGuild() {
        // Their posts are threads, which have their own read states
        val states = mapOf(102L to DomainUnreadState(102, 0, 10))
        assertFalse(UnreadRules.guildUnread(listOf(forum), states, mapOf(102L to 20L), null, 0).unread)
    }

    @Test
    fun joinFloorHidesOlderMessages() {
        assertFalse(UnreadRules.guildUnread(listOf(memes), emptyMap(), unread, null, now = 0, floor = 30).unread)
        assertTrue(UnreadRules.guildUnread(listOf(memes), emptyMap(), unread, null, now = 0, floor = 5).unread)
    }
}
