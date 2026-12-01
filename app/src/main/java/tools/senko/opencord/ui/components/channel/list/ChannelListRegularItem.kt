package tools.senko.opencord.ui.components.channel.list

import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tools.senko.opencord.ui.components.indicator.MentionCountBadge
import tools.senko.opencord.ui.components.indicator.UnreadIndicator
import tools.senko.opencord.ui.util.ContentAlpha
import tools.senko.opencord.ui.util.ProvideContentAlpha

@Composable
fun ChannelListRegularItem(
    onClick: () -> Unit,
    title: @Composable () -> Unit,
    icon: @Composable () -> Unit,
    selected: Boolean,
    showUnread: Boolean,
    modifier: Modifier = Modifier,
    mentionCount: Int = 0,
    onLongClick: (() -> Unit)? = null,
    /** Muted channels are faded further than read ones */
    muted: Boolean = false,
) {
    val indicatorFraction by animateFloatAsState(if (selected) 0.7f else 0.15f)
    val tonalElevation by animateDpAsState(if (selected) 5.dp else 0.dp)
    val showIndicator by remember(selected, showUnread) { derivedStateOf { selected || showUnread } }

    Box(
        modifier = modifier.height(36.dp),
    ) {
        AnimatedVisibility(
            modifier = Modifier.align(Alignment.CenterStart),
            visible = showIndicator,
            enter = slideInHorizontally(),
            exit = slideOutHorizontally(),
        ) {
            UnreadIndicator(
                modifier = Modifier.fillMaxHeight(indicatorFraction),
            )
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .clip(MaterialTheme.shapes.medium)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            shape = MaterialTheme.shapes.medium,
            tonalElevation = tonalElevation,
        ) {
            Row(
                modifier = Modifier.padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val alpha = when {
                    showIndicator -> ContentAlpha.full
                    muted -> ContentAlpha.extraLow
                    else -> ContentAlpha.medium
                }
                ProvideContentAlpha(alpha) {
                    Box(
                        modifier = Modifier.size(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        icon()
                    }
                    ProvideTextStyle(MaterialTheme.typography.titleMedium) {
                        title()
                    }
                }

                if (mentionCount > 0) {
                    Spacer(Modifier.weight(1f))
                    MentionCountBadge(
                        mentionCount = mentionCount,
                        modifier = Modifier
                            .padding(end = 4.dp),
                    )
                }
            }
        }
    }
}
