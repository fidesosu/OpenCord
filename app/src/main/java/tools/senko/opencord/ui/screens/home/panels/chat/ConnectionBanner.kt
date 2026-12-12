package tools.senko.opencord.ui.screens.home.panels.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import tools.senko.opencord.manager.AccountSwitcher
import tools.senko.opencord.R
import tools.senko.opencord.gateway.DiscordGateway

/**
 * "Connecting…" while the gateway is down, so it's clear why nothing new arrives. Waits a
 * moment before showing, so a quick reconnect doesn't flash it. When Discord refuses the connection
 * for good, says so right away, with the way out.
 */
@Composable
fun ConnectionBanner(modifier: Modifier = Modifier) {
    val gateway: DiscordGateway = koinInject()
    val accountSwitcher: AccountSwitcher = koinInject()
    val scope = rememberCoroutineScope()
    val state by gateway.state.collectAsState(initial = DiscordGateway.State.Connected)
    var show by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        when (state) {
            DiscordGateway.State.Connected -> show = false
            // Nothing will change by waiting, so no grace period
            is DiscordGateway.State.Rejected -> show = true
            else -> {
                delay(SHOW_DELAY_MS)
                show = true
            }
        }
    }

    AnimatedVisibility(
        visible = show,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier,
    ) {
        val rejected = state as? DiscordGateway.State.Rejected
        Surface(
            color = if (rejected != null) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = if (rejected != null) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (rejected != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 16.dp, end = 8.dp),
                ) {
                    Text(
                        text = stringResource(if (rejected.loggedOut) R.string.connection_logged_out else R.string.connection_rejected),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            scope.launch {
                                if (rejected.loggedOut) accountSwitcher.removeCurrentAccount() else gateway.connect()
                            }
                        },
                    ) {
                        Text(stringResource(if (rejected.loggedOut) R.string.connection_log_in_again else R.string.action_retry))
                    }
                }
            } else {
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
}

private const val SHOW_DELAY_MS = 2000L
