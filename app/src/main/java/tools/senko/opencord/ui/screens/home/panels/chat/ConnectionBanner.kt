package tools.senko.opencord.ui.screens.home.panels.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.gateway.DiscordGateway

/**
 * "Connecting…" while the gateway is down, so it's clear why nothing new arrives. Waits a
 * moment before showing, so a quick reconnect doesn't flash it.
 */
@Composable
fun ConnectionBanner(modifier: Modifier = Modifier) {
    val gateway: DiscordGateway = koinInject()
    val state by gateway.state.collectAsState(initial = DiscordGateway.State.Connected)
    var show by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        if (state == DiscordGateway.State.Connected) {
            show = false
        } else {
            delay(SHOW_DELAY_MS)
            show = true
        }
    }

    AnimatedVisibility(
        visible = show,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                modifier = Modifier.padding(vertical = 6.dp),
            ) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.connection_connecting),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

private const val SHOW_DELAY_MS = 2000L
