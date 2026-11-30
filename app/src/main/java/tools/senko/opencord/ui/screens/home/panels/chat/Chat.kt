package tools.senko.opencord.ui.screens.home.panels.chat

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tools.senko.opencord.R
import tools.senko.opencord.ui.screens.home.panels.chatinput.ChatInput
import tools.senko.opencord.ui.viewmodel.ChatViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun Chat(
    onChannelsButtonClick: () -> Unit,
    onMembersButtonClick: () -> Unit,
    onPinsButtonClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = koinViewModel(),
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (viewModel.channelName.isNotEmpty() && !viewModel.isDirectMessage) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tag),
                                contentDescription = null,
                                modifier = Modifier,
                            )
                        }
                        Text(
                            text = if (viewModel.isDirectMessage) "@${viewModel.channelName}" else viewModel.channelName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onChannelsButtonClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_menu),
                            contentDescription = stringResource(R.string.chat_open_channels),
                        )
                    }
                },
                actions = {
                    // Pins and members belong to a channel
                    if (viewModel.state == ChatViewModel.State.Unselected) return@TopAppBar
                    IconButton(onClick = onPinsButtonClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_pin),
                            contentDescription = stringResource(R.string.chat_open_pins),
                        )
                    }
                    IconButton(onMembersButtonClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_people),
                            contentDescription = stringResource(R.string.chat_open_members),
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            when (viewModel.state) {
                is ChatViewModel.State.Unselected -> {
                    ChatUnselected(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                    )
                }
                is ChatViewModel.State.Loading -> {
                    ChatLoading(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                    )
                }
                is ChatViewModel.State.Loaded -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                    ) {
                        ChatLoaded(
                            viewModel = viewModel,
                            modifier = Modifier
                                .fillMaxSize()
                                .weight(1f),
                        )

                        if (!viewModel.canSendMessages) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.chat_no_send_permission),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        } else ChatInput(
                            modifier = Modifier.padding(
                                start = 8.dp,
                                end = 8.dp,
                                bottom = 4.dp,
                            ),
                            hint = {
                                Text(
                                    stringResource(
                                        if (viewModel.isDirectMessage) R.string.chat_input_hint_dm else R.string.chat_input_hint,
                                        viewModel.channelName,
                                    ),
                                )
                            },
                        )
                    }
                }
                is ChatViewModel.State.Error -> {
                    ChatError(
                        onRetry = { viewModel.load(refresh = true) },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                    )
                }
            }
        }
    }
}
