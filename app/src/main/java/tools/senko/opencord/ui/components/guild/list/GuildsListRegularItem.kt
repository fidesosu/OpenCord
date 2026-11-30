package tools.senko.opencord.ui.components.guild.list

import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Badge
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import tools.senko.opencord.ui.components.indicator.UnreadIndicator

@Composable
fun RegularGuildItem(
    onClick: () -> Unit,
    selected: Boolean,
    showIndicator: Boolean,
    modifier: Modifier = Modifier,
    mentionCount: Int = 0,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val indicatorFraction by animateFloatAsState(if (selected) 0.8f else 0.15f)
    val imageCornerRadius by animateIntAsState(if (selected) 25 else 50)
    val indicatorVisible by remember(showIndicator, selected) { derivedStateOf { showIndicator || selected } }

    Box(
        modifier = modifier.height(48.dp),
    ) {
        AnimatedVisibility(
            modifier = Modifier.align(Alignment.CenterStart),
            visible = indicatorVisible,
            enter = slideInHorizontally(),
            exit = slideOutHorizontally(),
        ) {
            UnreadIndicator(
                modifier = Modifier.fillMaxHeight(indicatorFraction),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 12.dp)
                .size(48.dp)
                .clip(RoundedCornerShape(imageCornerRadius))
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
        AnimatedVisibility(
            visible = mentionCount > 0,
            enter = scaleIn(),
            exit = scaleOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = 18.dp, y = 18.dp),
        ) {
            MentionBadge(count = mentionCount)
        }
    }
}

/** A mention count with a ring in the background color, so it reads as cut out of the icon */
@Composable
fun MentionBadge(count: Int, modifier: Modifier = Modifier) {
    Badge(
        modifier = modifier.border(3.dp, MaterialTheme.colorScheme.surface, CircleShape),
        containerColor = MaterialTheme.colorScheme.error,
        contentColor = MaterialTheme.colorScheme.onError,
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}
