package tools.senko.opencord.ui.screens.home.panels.currentuser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import tools.senko.opencord.R
import tools.senko.opencord.ui.screens.home.panels.currentuser.sheet.CurrentUserSheet
import tools.senko.opencord.ui.screens.profile.UserProfileSheet
import tools.senko.opencord.ui.viewmodel.CurrentUserViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CurrentUser(
    modifier: Modifier = Modifier,
    onSettingsClick: () -> Unit,
    viewModel: CurrentUserViewModel = koinViewModel()
) {
    var showStatusSheet by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier,
        onClick = { showStatusSheet = true },
        enabled = viewModel.state == CurrentUserViewModel.State.Loaded,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 1.dp,
    ) {
        when (viewModel.state) {
            CurrentUserViewModel.State.Loading -> {
                CurrentUserLoading(
                    onSettingsClick = onSettingsClick,
                )
            }
            CurrentUserViewModel.State.Loaded -> {
                CurrentUserLoaded(
                    onSettingsClick = onSettingsClick,
                    avatarUrl = viewModel.avatarUrl,
                    username = viewModel.username,
                    discriminator = viewModel.discriminator,
                    status = viewModel.userStatus,
                    isStreaming = viewModel.isStreaming,
                    customStatus = viewModel.userCustomStatus,
                    customStatusEmoji = viewModel.customStatusEmoji,
                )
            }
            CurrentUserViewModel.State.Error -> {
                // The connection banner above the chat explains why and offers the way out
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(start = 16.dp, end = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.current_user_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.settings_open),
                        )
                    }
                }
            }
        }
    }

    if (showStatusSheet) {
        CurrentUserSheet(
            onClose = { showStatusSheet = false },
            onViewProfile = {
                showStatusSheet = false
                showProfile = true
            },
            viewModel = viewModel,
        )
    }

    if (showProfile) {
        UserProfileSheet(
            userId = viewModel.userId,
            guildId = null,
            onDismiss = { showProfile = false },
        )
    }
}
