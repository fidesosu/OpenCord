package tools.senko.opencord.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.notifications.GuildNotificationSettings
import tools.senko.opencord.notifications.GuildNotificationSettings.Level
import tools.senko.opencord.notifications.NotificationRules
import tools.senko.opencord.store.GuildSettingsStore

/**
 * Mute and notification settings for a server or a channel, as the second step of their
 * long-press menus: [menuActions] go in the first sheet, [Sheets] shows the step they open.
 */
@Stable
class NotificationMenu internal constructor(
    private val store: GuildSettingsStore,
    private val toasts: ToastManager,
    private val scope: CoroutineScope,
) {
    /** What the second sheet is for, if open */
    private data class Target(val guildId: Long?, val channelId: Long?, val name: String, val step: Step)

    private enum class Step { Mute, Notifications }

    private var open by mutableStateOf<Target?>(null)

    private fun settingsOf(guildId: Long?) = store.settings.value[guildId ?: 0L]

    fun isMuted(guildId: Long?, channelId: Long?): Boolean {
        val settings = settingsOf(guildId)
        val now = System.currentTimeMillis()
        return if (channelId == null) settings?.isMuted(now) == true
        else NotificationRules.isChannelMuted(settings, listOf(channelId), now)
    }

    private fun run(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                toasts.showToast(R.string.notify_error)
            }
        }
    }

    /**
     * Mute/unmute and (for servers and their channels) notification settings, for the first
     * sheet of a long-press menu. [guildId] is null for DMs.
     */
    @Composable
    fun menuActions(guildId: Long?, channelId: Long?, name: String): List<SheetAction> {
        // Read so the labels follow the settings
        store.settings.collectAsState().value
        val muted = isMuted(guildId, channelId)
        val isChannel = channelId != null
        val muteLabel = stringResource(
            when {
                guildId == null && muted -> R.string.dm_action_unmute
                guildId == null -> R.string.dm_action_mute
                isChannel && muted -> R.string.channel_action_unmute
                isChannel -> R.string.channel_action_mute
                muted -> R.string.guild_action_unmute
                else -> R.string.guild_action_mute
            },
        )
        return listOfNotNull(
            SheetAction(muteLabel, if (muted) R.drawable.ic_notifications else R.drawable.ic_notifications_off) {
                if (muted) {
                    run { store.setMuted(guildId, channelId, muted = false) }
                } else {
                    open = Target(guildId, channelId, name, Step.Mute)
                }
            },
            guildId?.let {
                SheetAction(stringResource(R.string.action_notification_settings), R.drawable.ic_notifications) {
                    open = Target(guildId, channelId, name, Step.Notifications)
                }
            },
        )
    }

    @Composable
    fun Sheets() {
        val target = open ?: return
        val close = { open = null }
        when (target.step) {
            Step.Mute -> ActionSheet(
                title = stringResource(R.string.mute_title, target.name),
                onDismiss = close,
                actions = MUTE_DURATIONS.map { (label, duration) ->
                    SheetAction(stringResource(label), null) {
                        run { store.setMuted(target.guildId, target.channelId, muted = true, durationMs = duration) }
                    }
                },
            )
            Step.Notifications -> {
                val guildId = target.guildId ?: return
                val all by store.settings.collectAsState()
                val settings = all[guildId] ?: GuildNotificationSettings()
                val current = if (target.channelId == null) {
                    settings.level ?: store.guildDefault(guildId)
                } else {
                    settings.channels[target.channelId]?.level
                }
                val levels = buildList {
                    add(Level.All to R.string.notify_all)
                    add(Level.Mentions to R.string.notify_mentions)
                    add(Level.Nothing to R.string.notify_nothing)
                    if (target.channelId != null) add(null to R.string.notify_server_default)
                }
                ActionSheet(
                    title = target.name,
                    onDismiss = close,
                    actions = levels.map { (level, label) ->
                        SheetAction(stringResource(label), if (level == current) R.drawable.ic_check else null) {
                            run { store.setLevel(guildId, target.channelId, level) }
                        }
                    } + if (target.channelId == null) listOf(
                        SheetAction(
                            stringResource(R.string.notify_suppress_everyone),
                            if (settings.suppressEveryone) R.drawable.ic_check else null,
                        ) { run { store.setSuppressEveryone(guildId, !settings.suppressEveryone) } },
                        SheetAction(
                            stringResource(R.string.notify_suppress_roles),
                            if (settings.suppressRoles) R.drawable.ic_check else null,
                        ) { run { store.setSuppressRoles(guildId, !settings.suppressRoles) } },
                    ) else emptyList(),
                )
            }
        }
    }

    private companion object {
        const val MINUTE = 60_000L
        val MUTE_DURATIONS = listOf(
            R.string.mute_15_minutes to 15 * MINUTE,
            R.string.mute_1_hour to 60 * MINUTE,
            R.string.mute_3_hours to 3 * 60 * MINUTE,
            R.string.mute_8_hours to 8 * 60 * MINUTE,
            R.string.mute_24_hours to 24 * 60 * MINUTE,
            R.string.mute_forever to null,
        )
    }
}

@Composable
fun rememberNotificationMenu(): NotificationMenu {
    val store = koinInject<GuildSettingsStore>()
    val toasts = koinInject<ToastManager>()
    val scope = rememberCoroutineScope()
    return remember(store, toasts, scope) { NotificationMenu(store, toasts, scope) }
}
