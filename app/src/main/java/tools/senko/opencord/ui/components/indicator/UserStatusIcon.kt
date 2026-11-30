package tools.senko.opencord.ui.components.indicator

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import tools.senko.opencord.R
import tools.senko.opencord.domain.usersettings.DomainUserStatus

@Composable
fun UserStatusIcon(
    userStatus: DomainUserStatus,
    isStreaming: Boolean,
    modifier: Modifier = Modifier,
) {
    val statusIcon by remember(isStreaming, userStatus) {
        derivedStateOf {
            if (isStreaming)
                R.drawable.ic_status_streaming
            else when (userStatus) {
                DomainUserStatus.Online -> R.drawable.ic_status_online
                DomainUserStatus.Invisible -> R.drawable.ic_status_invisible
                DomainUserStatus.Idle -> R.drawable.ic_status_idle
                DomainUserStatus.Dnd -> R.drawable.ic_status_dnd
            }
        }
    }

    AnimatedContent(
        targetState = statusIcon,
        transitionSpec = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Up) togetherWith slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Up) },
    ) { icon ->
        Icon(
            modifier = modifier,
            painter = painterResource(icon),
            contentDescription = null,
            tint = Color.Unspecified,
        )
    }
}

/** A status dot with a ring in the background color, for the corner of an avatar */
@Composable
fun StatusBadge(
    status: DomainUserStatus,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.CircleShape,
        color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
        modifier = modifier,
    ) {
        UserStatusIcon(
            userStatus = status,
            isStreaming = false,
            modifier = Modifier.padding(2.dp),
        )
    }
}
