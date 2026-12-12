package tools.senko.opencord.domain.usersettings

import androidx.compose.runtime.Immutable
import com.github.materiiapps.partial.Partialize
import com.github.materiiapps.partial.map
import tools.senko.opencord.rest.models.user.settings.ApiUserSettings
import tools.senko.opencord.rest.models.user.settings.ApiUserSettingsPartial

@Immutable
@Partialize
data class DomainUserSettings(
    val locale: String,
    val showCurrentGame: Boolean,
//    val restrictedGuilds: List<Long>
//    val defaultGuildsRestricted: Boolean,
    val inlineAttachmentMedia: Boolean,
    val inlineEmbedMedia: Boolean,
    val gifAutoPlay: Boolean,
    val renderEmbeds: Boolean,
    val renderReactions: Boolean,
    val animateEmoji: Boolean,
    val enableTTSCommand: Boolean,
    val messageDisplayCompact: Boolean,
    val convertEmoticons: Boolean,
    /** 0 off, 1 DMs from non-friends, 2 all DMs */
    val explicitContentFilter: Int,
    val disableGamesTab: Boolean,
    val theme: DomainThemeSetting,
    val developerMode: Boolean,
    val detectPlatformAccounts: Boolean,
    val status: DomainUserStatus,
    val afkTimeout: Int,
    val timezoneOffset: Int,
    val streamNotificationsEnabled: Boolean,
    val allowAccessibilityDetection: Boolean,
    val contactSyncEnabled: Boolean,
    val nativePhoneIntegrationEnabled: Boolean,
    val animateStickers: Int, // int??
    val friendDiscoveryFlags: Int, // int??
    val viewNsfwGuilds: Boolean,
    val passwordless: Boolean,
    val friendSourceFlags: DomainFriendSources,
    val guildFolders: List<DomainGuildFolder>,
    val customStatus: DomainCustomStatus?,
)

fun ApiUserSettings.toDomain(): DomainUserSettings {
    // Values we don't know (newer themes, odd statuses) fall back instead of failing READY
    val domainTheme = DomainThemeSetting.fromValue(theme) ?: DomainThemeSetting.Dark
    val domainStatus = DomainUserStatus.fromValue(status) ?: DomainUserStatus.Online

    return DomainUserSettings(
        locale = locale,
        showCurrentGame = showCurrentGame,
        inlineAttachmentMedia = inlineAttachmentMedia,
        inlineEmbedMedia = inlineEmbedMedia,
        gifAutoPlay = gifAutoPlay,
        renderEmbeds = renderEmbeds,
        renderReactions = renderReactions,
        animateEmoji = animateEmoji,
        enableTTSCommand = enableTTSCommand,
        messageDisplayCompact = messageDisplayCompact,
        convertEmoticons = convertEmoticons,
        explicitContentFilter = explicitContentFilter,
        disableGamesTab = disableGamesTab,
        theme = domainTheme,
        developerMode = developerMode,
        detectPlatformAccounts = detectPlatformAccounts,
        status = domainStatus,
        afkTimeout = afkTimeout,
        timezoneOffset = timezoneOffset,
        streamNotificationsEnabled = streamNotificationsEnabled,
        allowAccessibilityDetection = allowAccessibilityDetection,
        contactSyncEnabled = contactSyncEnabled,
        nativePhoneIntegrationEnabled = nativePhoneIntegrationEnabled,
        animateStickers = animateStickers,
        friendDiscoveryFlags = friendDiscoveryFlags,
        viewNsfwGuilds = viewNsfwGuilds,
        passwordless = passwordless,
        friendSourceFlags = friendSourceFlags.toDomain(),
        guildFolders = guildFolders.map { it.toDomain() },
        customStatus = customStatus?.toDomain(),
    )
}

fun ApiUserSettingsPartial.toDomain(): DomainUserSettingsPartial {
    return DomainUserSettingsPartial(
        locale = locale,
        showCurrentGame = showCurrentGame,
        inlineAttachmentMedia = inlineAttachmentMedia,
        inlineEmbedMedia = inlineEmbedMedia,
        gifAutoPlay = gifAutoPlay,
        renderEmbeds = renderEmbeds,
        renderReactions = renderReactions,
        animateEmoji = animateEmoji,
        enableTTSCommand = enableTTSCommand,
        messageDisplayCompact = messageDisplayCompact,
        convertEmoticons = convertEmoticons,
        explicitContentFilter = explicitContentFilter,
        disableGamesTab = disableGamesTab,
        theme = theme.map { DomainThemeSetting.fromValue(it) ?: DomainThemeSetting.Dark },
        developerMode = developerMode,
        detectPlatformAccounts = detectPlatformAccounts,
        status = status.map { DomainUserStatus.fromValue(it) ?: DomainUserStatus.Online },
        afkTimeout = afkTimeout,
        timezoneOffset = timezoneOffset,
        streamNotificationsEnabled = streamNotificationsEnabled,
        allowAccessibilityDetection = allowAccessibilityDetection,
        contactSyncEnabled = contactSyncEnabled,
        nativePhoneIntegrationEnabled = nativePhoneIntegrationEnabled,
        animateStickers = animateStickers,
        friendDiscoveryFlags = friendDiscoveryFlags,
        viewNsfwGuilds = viewNsfwGuilds,
        passwordless = passwordless,
        friendSourceFlags = friendSourceFlags.map { it.toDomain() },
        guildFolders = guildFolders.map { guildFolders ->
            guildFolders.map { it.toDomain() }
        },
        customStatus = customStatus.map { it?.toDomain() },
    )
}
