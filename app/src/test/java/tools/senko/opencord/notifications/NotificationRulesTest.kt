package tools.senko.opencord.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tools.senko.opencord.notifications.GuildNotificationSettings.Level

class NotificationRulesTest {
    private val me = 1L

    private fun message(
        guildId: Long? = 10,
        channelId: Long = 100,
        parents: List<Long> = emptyList(),
        author: Long = 2,
        users: List<Long> = emptyList(),
        roles: List<Long> = emptyList(),
        everyone: Boolean = false,
    ) = IncomingMessage(author, channelId, parents, guildId, users, roles, everyone)

    private fun notifies(
        message: IncomingMessage,
        settings: GuildNotificationSettings? = null,
        default: Level = Level.Mentions,
        myRoles: List<Long> = emptyList(),
        viewing: Long? = null,
    ) = NotificationRules.shouldNotify(message, me, myRoles, settings, default, viewing)

    @Test
    fun dmsNotifyUnlessMuted() {
        assertTrue(notifies(message(guildId = null)))
        val muted = GuildNotificationSettings(channels = mapOf(100L to ChannelNotificationSettings(muted = true)))
        assertFalse(notifies(message(guildId = null), muted))
    }

    @Test
    fun ownMessagesAndTheOpenChannelDoNot() {
        assertFalse(notifies(message(guildId = null, author = me)))
        assertFalse(notifies(message(guildId = null), viewing = 100))
    }

    @Test
    fun mentionsOnlyByDefault() {
        assertFalse(notifies(message()))
        assertTrue(notifies(message(users = listOf(me))))
        assertTrue(notifies(message(everyone = true)))
        assertTrue(notifies(message(roles = listOf(5)), myRoles = listOf(5)))
        assertFalse(notifies(message(roles = listOf(6)), myRoles = listOf(5)))
    }

    @Test
    fun suppressedEveryoneAndRoles() {
        val settings = GuildNotificationSettings(suppressEveryone = true, suppressRoles = true)
        assertFalse(notifies(message(everyone = true), settings))
        assertFalse(notifies(message(roles = listOf(5)), settings, myRoles = listOf(5)))
        assertTrue(notifies(message(users = listOf(me)), settings))
    }

    @Test
    fun channelOverridesBeatTheGuild() {
        val settings = GuildNotificationSettings(
            level = Level.Nothing,
            channels = mapOf(100L to ChannelNotificationSettings(level = Level.All)),
        )
        assertTrue(notifies(message(), settings))
        assertFalse(notifies(message(channelId = 101), settings))
    }

    @Test
    fun threadsFollowTheirChannel() {
        val settings = GuildNotificationSettings(channels = mapOf(100L to ChannelNotificationSettings(muted = true)))
        assertFalse(notifies(message(channelId = 555, parents = listOf(100), users = listOf(me)), settings))
    }

    @Test
    fun mutedGuildIsSilent() {
        assertFalse(notifies(message(users = listOf(me)), GuildNotificationSettings(muted = true)))
    }

    @Test
    fun mutedCategoryMutesItsChannelsAndTheirThreads() {
        val settings = GuildNotificationSettings(channels = mapOf(7L to ChannelNotificationSettings(muted = true)))
        assertFalse(notifies(message(parents = listOf(7), users = listOf(me)), settings))
        assertFalse(notifies(message(channelId = 555, parents = listOf(100, 7), users = listOf(me)), settings))
    }

    @Test
    fun timedMuteEnds() {
        val ended = GuildNotificationSettings(muted = true, muteEndsAt = 1_000)
        assertTrue(NotificationRules.shouldNotify(message(users = listOf(me)), me, emptyList(), ended, Level.Mentions, null, now = 2_000))
        assertFalse(NotificationRules.shouldNotify(message(users = listOf(me)), me, emptyList(), ended, Level.Mentions, null, now = 500))
    }

    @Test
    fun mentionsRespectSuppressFlags() {
        val suppressed = GuildNotificationSettings(suppressEveryone = true, suppressRoles = true)
        assertFalse(NotificationRules.mentionsMe(message(everyone = true), me, emptyList(), suppressed))
        assertFalse(NotificationRules.mentionsMe(message(roles = listOf(5)), me, listOf(5L), suppressed))
        assertTrue(NotificationRules.mentionsMe(message(roles = listOf(5)), me, listOf(5L), null))
        assertTrue(NotificationRules.mentionsMe(message(users = listOf(me)), me, emptyList(), suppressed))
        assertTrue(NotificationRules.mentionsMe(message(guildId = null), me, emptyList(), null))
    }
}
