package tools.senko.opencord.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.github.materiiapps.partial.Partial
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.domain.usersettings.DomainUserSettingsPartial
import tools.senko.opencord.store.ChatDisplayPrefs
import tools.senko.opencord.store.ChatDisplayStore
import tools.senko.opencord.store.DataSaverMode

/**
 * How chat looks: Discord's display settings (synced, changed on Discord too), the app's
 * media link and data saver options, and the explicit media filter's level
 */
@Composable
fun DisplaySettingsSection(
    store: ChatDisplayStore = koinInject(),
) {
    val prefs by store.prefs.collectAsState()
    val synced = prefs.discordLoaded

    /** Changes one of Discord's settings, shown here right away */
    fun discord(partial: DomainUserSettingsPartial, optimistic: (ChatDisplayPrefs) -> ChatDisplayPrefs) =
        store.updateDiscord(partial, optimistic)

    Section(title = stringResource(R.string.display_settings_title)) {
        SwitchRow(
            title = stringResource(R.string.display_settings_compact),
            subtitle = stringResource(R.string.display_settings_compact_desc),
            checked = prefs.compact,
            enabled = synced,
            onCheckedChange = { v ->
                discord(DomainUserSettingsPartial(messageDisplayCompact = Partial.Value(v))) { it.copy(compact = v) }
            },
        )
        SwitchRow(
            title = stringResource(R.string.display_settings_gif_autoplay),
            subtitle = stringResource(R.string.display_settings_gif_autoplay_desc),
            checked = prefs.gifAutoPlay,
            enabled = synced,
            onCheckedChange = { v ->
                discord(DomainUserSettingsPartial(gifAutoPlay = Partial.Value(v))) { it.copy(gifAutoPlay = v) }
            },
        )
        SwitchRow(
            title = stringResource(R.string.display_settings_animate_emoji),
            subtitle = stringResource(R.string.display_settings_animate_emoji_desc),
            checked = prefs.animateEmoji,
            enabled = synced,
            onCheckedChange = { v ->
                discord(DomainUserSettingsPartial(animateEmoji = Partial.Value(v))) { it.copy(animateEmoji = v) }
            },
        )
        SwitchRow(
            title = stringResource(R.string.display_settings_render_embeds),
            subtitle = stringResource(R.string.display_settings_render_embeds_desc),
            checked = prefs.renderEmbeds,
            enabled = synced,
            onCheckedChange = { v ->
                discord(DomainUserSettingsPartial(renderEmbeds = Partial.Value(v))) { it.copy(renderEmbeds = v) }
            },
        )
        SwitchRow(
            title = stringResource(R.string.display_settings_inline_embed_media),
            subtitle = stringResource(R.string.display_settings_inline_embed_media_desc),
            checked = prefs.inlineEmbedMedia,
            enabled = synced && prefs.renderEmbeds,
            onCheckedChange = { v ->
                discord(DomainUserSettingsPartial(inlineEmbedMedia = Partial.Value(v))) { it.copy(inlineEmbedMedia = v) }
            },
        )
        SwitchRow(
            title = stringResource(R.string.display_settings_inline_attachment_media),
            subtitle = stringResource(R.string.display_settings_inline_attachment_media_desc),
            checked = prefs.inlineAttachmentMedia,
            enabled = synced,
            onCheckedChange = { v ->
                discord(DomainUserSettingsPartial(inlineAttachmentMedia = Partial.Value(v))) { it.copy(inlineAttachmentMedia = v) }
            },
        )
        SwitchRow(
            title = stringResource(R.string.display_settings_render_reactions),
            subtitle = stringResource(R.string.display_settings_render_reactions_desc),
            checked = prefs.renderReactions,
            enabled = synced,
            onCheckedChange = { v ->
                discord(DomainUserSettingsPartial(renderReactions = Partial.Value(v))) { it.copy(renderReactions = v) }
            },
        )
        Text(
            text = stringResource(R.string.display_settings_synced_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

        SwitchRow(
            title = stringResource(R.string.display_settings_show_media_links),
            subtitle = stringResource(R.string.display_settings_show_media_links_desc),
            checked = prefs.showMediaLinks,
            onCheckedChange = store::setShowMediaLinks,
        )
        DataSaverSetting(
            mode = prefs.dataSaver,
            active = prefs.dataSaverActive,
            onModeChange = store::setDataSaver,
        )
        HorizontalDivider()

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = stringResource(R.string.display_settings_explicit_filter),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(
                    when {
                        prefs.explicitContentFilter <= 0 -> R.string.display_settings_explicit_filter_off
                        prefs.explicitContentFilter == 1 -> R.string.display_settings_explicit_filter_non_friends
                        else -> R.string.display_settings_explicit_filter_all
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.display_settings_explicit_filter_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Off, on mobile (metered) data, or always */
@Composable
private fun DataSaverSetting(
    mode: DataSaverMode,
    active: Boolean,
    onModeChange: (DataSaverMode) -> Unit,
) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)) {
        Text(
            text = stringResource(R.string.display_settings_data_saver),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(
                if (active) R.string.display_settings_data_saver_active else R.string.display_settings_data_saver_desc,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            val modes = DataSaverMode.entries
            modes.forEachIndexed { i, m ->
                SegmentedButton(
                    selected = mode == m,
                    onClick = { onModeChange(m) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = modes.size),
                ) {
                    Text(
                        stringResource(
                            when (m) {
                                DataSaverMode.Off -> R.string.display_settings_data_saver_off
                                DataSaverMode.MobileData -> R.string.display_settings_data_saver_mobile
                                DataSaverMode.Always -> R.string.display_settings_data_saver_always
                            },
                        ),
                    )
                }
            }
        }
    }
}

/** A titled card, like the other settings sections */
@Composable
private fun Section(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp),
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .alpha(if (enabled) 1f else 0.38f),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // The row handles clicks, so the switch is just the visual
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}
