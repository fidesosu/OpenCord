package tools.senko.opencord.ui.screens.home.panels.messagemenu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tools.senko.opencord.R
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji
import tools.senko.opencord.domain.emoji.DomainUnknownEmoji
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.viewmodel.MessageMenuViewModel

@Composable
fun MessageMenuLoaded(
    viewModel: MessageMenuViewModel,
    onAddReaction: () -> Unit,
) {
    val target = viewModel.target ?: return

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
    ) {
        MessageMenuPreviewMessage(
            message = target.message,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
        )

        if (viewModel.canReact) {
            QuickReactions(
                emojis = viewModel.frequentReactions,
                onReact = viewModel::onReact,
                onAddReaction = onAddReaction,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        } else {
            Spacer(Modifier.height(12.dp))
        }

        // One grouped surface, like a settings list, rather than a card per action
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                for (action in viewModel.actionRegistry.actions) {
                    if (!action.isVisible(target)) continue
                    MessageActionRow(
                        action = action,
                        onClick = { action.onClick(target) },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickReactions(
    emojis: List<DomainEmoji>,
    onReact: (DomainEmoji) -> Unit,
    onAddReaction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        for (emoji in emojis) {
            ReactionCircle(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onReact(emoji)
                },
            ) {
                when (emoji) {
                    is DomainUnicodeEmoji -> Text(text = emoji.emoji, fontSize = 22.sp)
                    is DomainGuildEmoji -> OCImage(
                        url = emoji.url,
                        size = OCSize(64, 64),
                        modifier = Modifier.size(24.dp),
                    )
                    is DomainUnknownEmoji -> {}
                }
            }
        }

        ReactionCircle(onClick = onAddReaction) {
            Icon(
                painter = painterResource(R.drawable.ic_add_reaction),
                contentDescription = stringResource(R.string.message_action_add_reaction),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun ReactionCircle(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = CircleShape,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(contentAlignment = Alignment.Center) { content() }
        }
    }
}

@Composable
private fun MessageActionRow(action: MessageAction, onClick: () -> Unit) {
    val color = if (action.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        Icon(
            painter = painterResource(action.icon),
            contentDescription = null,
            tint = if (action.destructive) color else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = stringResource(action.label),
            style = MaterialTheme.typography.bodyLarge,
            color = color,
        )
    }
}
