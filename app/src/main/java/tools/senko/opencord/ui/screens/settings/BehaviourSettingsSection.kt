package tools.senko.opencord.ui.screens.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel
import tools.senko.opencord.R
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.manager.QuickReactionMode
import tools.senko.opencord.ui.components.emoji.EmojiGlyph
import tools.senko.opencord.ui.components.emoji.EmojiPickerSheet
import tools.senko.opencord.ui.components.emoji.EmptyEmojiSlot
import tools.senko.opencord.ui.viewmodel.BehaviourSettingsViewModel

/**
 * Privacy and behaviour: typing and read receipts, the message menu's quick reactions, and the
 * two Discord settings the app follows (developer mode, emoticon conversion), synced with Discord
 */
@Composable
fun BehaviourSettingsSection(
    viewModel: BehaviourSettingsViewModel = koinViewModel(),
) {
    val settings by viewModel.settings.collectAsState()

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Section(title = stringResource(R.string.settings_privacy)) {
            SwitchRow(
                title = stringResource(R.string.settings_send_typing),
                subtitle = stringResource(R.string.settings_send_typing_desc),
                checked = settings.sendTyping,
                onCheckedChange = viewModel::setSendTyping,
            )
            SwitchRow(
                title = stringResource(R.string.settings_auto_mark_read),
                subtitle = stringResource(R.string.settings_auto_mark_read_desc),
                checked = settings.autoMarkRead,
                onCheckedChange = viewModel::setAutoMarkRead,
            )
        }

        Section(title = stringResource(R.string.settings_messages)) {
            QuickReactionsSetting(
                mode = settings.quickReactionMode,
                custom = settings.customQuickReactions,
                onModeChange = viewModel::setQuickReactionMode,
                onSlotChange = viewModel::setQuickReaction,
            )
            SwitchRow(
                title = stringResource(R.string.settings_convert_emoticons),
                subtitle = stringResource(R.string.settings_convert_emoticons_desc),
                checked = viewModel.convertEmoticons == true,
                enabled = viewModel.convertEmoticons != null,
                onCheckedChange = viewModel::setConvertEmoticons,
            )
            SwitchRow(
                title = stringResource(R.string.settings_developer_mode),
                subtitle = stringResource(R.string.settings_developer_mode_desc),
                checked = viewModel.developerMode == true,
                enabled = viewModel.developerMode != null,
                onCheckedChange = viewModel::setDeveloperMode,
            )
        }
    }
}

/** Frequently used or picked by hand; picked ones are six slots, each tapped to choose */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickReactionsSetting(
    mode: QuickReactionMode,
    custom: List<DomainEmoji?>,
    onModeChange: (QuickReactionMode) -> Unit,
    onSlotChange: (Int, DomainEmoji?) -> Unit,
) {
    var pickingSlot by remember { mutableStateOf<Int?>(null) }
    pickingSlot?.let { slot ->
        EmojiPickerSheet(
            guildId = null,
            onPick = {
                onSlotChange(slot, it)
                pickingSlot = null
            },
            onDismiss = { pickingSlot = null },
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(stringResource(R.string.settings_quick_reactions), style = MaterialTheme.typography.titleMedium)
        Text(
            text = stringResource(
                if (mode == QuickReactionMode.Frequent) R.string.settings_quick_reactions_frequent_desc
                else R.string.settings_quick_reactions_custom_desc,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val modes = QuickReactionMode.entries
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            for ((i, option) in modes.withIndex()) {
                SegmentedButton(
                    selected = mode == option,
                    onClick = { onModeChange(option) },
                    shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                ) {
                    Text(
                        stringResource(
                            when (option) {
                                QuickReactionMode.Frequent -> R.string.settings_quick_reactions_frequent
                                QuickReactionMode.Custom -> R.string.settings_quick_reactions_custom
                            },
                        ),
                    )
                }
            }
        }
        if (mode == QuickReactionMode.Custom) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                for ((i, emoji) in custom.withIndex()) {
                    ReactionSlot(
                        emoji = emoji,
                        onClick = { pickingSlot = i },
                        onClear = { onSlotChange(i, null) },
                    )
                }
            }
        }
    }
}

/** One picked quick reaction: tap to choose another, long-press or the badge to empty it */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReactionSlot(
    emoji: DomainEmoji?,
    onClick: () -> Unit,
    onClear: () -> Unit,
) {
    Box(modifier = Modifier.size(48.dp)) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .size(44.dp)
                .align(Alignment.Center)
                .clip(CircleShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = if (emoji != null) onClear else null,
                    onClickLabel = stringResource(R.string.custom_status_choose_emoji),
                ),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (emoji != null) {
                    EmojiGlyph(emoji = emoji, size = 26.dp)
                } else {
                    EmptyEmojiSlot(size = 28.dp)
                }
            }
        }
        if (emoji != null) {
            Surface(
                onClick = onClear,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .size(18.dp)
                    .align(Alignment.TopEnd),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_cancel),
                    contentDescription = stringResource(R.string.settings_quick_reactions_clear),
                    modifier = Modifier.padding(3.dp),
                )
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
