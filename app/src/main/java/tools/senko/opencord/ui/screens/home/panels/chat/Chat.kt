package tools.senko.opencord.ui.screens.home.panels.chat

import androidx.compose.ui.zIndex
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import org.koin.compose.koinInject
import tools.senko.opencord.ui.components.message.MessageContent
import tools.senko.opencord.util.MessageRenderContext
import tools.senko.opencord.util.SimpleAstParser
import tools.senko.simpleast.render
import androidx.annotation.DrawableRes
import tools.senko.opencord.domain.channel.DomainAnnouncementChannel
import tools.senko.opencord.domain.channel.DomainChannel
import tools.senko.opencord.domain.channel.DomainForumChannel
import tools.senko.opencord.domain.channel.DomainTextChannel
import tools.senko.opencord.domain.channel.DomainThreadChannel
import tools.senko.opencord.domain.channel.DomainVoiceChannel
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
    var showThreads by remember { mutableStateOf(false) }
    var showNewPost by remember { mutableStateOf(false) }
    var showTopic by remember { mutableStateOf(false) }

    if (showTopic) {
        val channel = viewModel.channel
        val topic = channelTopic(channel)
        if (channel != null && topic != null) {
            TopicSheet(channel = channel, topic = topic, onDismiss = { showTopic = false })
        } else {
            showTopic = false
        }
    }

    if (showThreads) {
        ThreadsSheet(
            channelId = viewModel.channelId,
            onOpen = viewModel::openThread,
            onDismiss = { showThreads = false },
        )
    }
    if (showNewPost) {
        CreateThreadDialog(
            title = stringResource(R.string.forum_new_post),
            initialName = "",
            withMessage = true,
            onConfirm = { title, content ->
                showNewPost = false
                viewModel.createForumPost(title, content)
            },
            onDismiss = { showNewPost = false },
        )
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    val topic = channelTopic(viewModel.channel)
                    Column(
                        modifier = if (topic != null) Modifier.clickable { showTopic = true } else Modifier,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (viewModel.channelName.isNotEmpty() && !viewModel.isDirectMessage) {
                                Icon(
                                    painter = painterResource(channelIcon(viewModel.channel)),
                                    contentDescription = null,
                                    modifier = Modifier,
                                )
                            }
                            Text(
                                text = if (viewModel.isDirectMessage) "@${viewModel.channelName}" else viewModel.channelName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = if (topic != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                            )
                        }
                        // The topic's first line; tapping the title shows all of it
                        if (topic != null) {
                            val rendered = rememberTopic(topic)
                            val end = rendered.indexOf('\n').takeIf { it >= 0 } ?: rendered.length
                            Text(
                                text = rendered.subSequence(0, end),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (viewModel.canGoBack) {
                        IconButton(onClick = viewModel::goBack) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_back),
                                contentDescription = stringResource(R.string.threads_back),
                            )
                        }
                    } else {
                        IconButton(onChannelsButtonClick) {
                            Icon(
                                painter = painterResource(R.drawable.ic_menu),
                                contentDescription = stringResource(R.string.chat_open_channels),
                            )
                        }
                    }
                },
                actions = {
                    // Pins and members belong to a channel
                    if (viewModel.state == ChatViewModel.State.Unselected) return@TopAppBar
                    val channel = viewModel.channel
                    if (channel is DomainTextChannel || channel is DomainAnnouncementChannel) {
                        IconButton(onClick = { showThreads = true }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_thread),
                                contentDescription = stringResource(R.string.threads_open),
                            )
                        }
                    }
                    if (channel !is DomainForumChannel) IconButton(onClick = onPinsButtonClick) {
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
            Box(Modifier.padding(top = paddingValues.calculateTopPadding()).zIndex(1f)) {
                ConnectionBanner()
            }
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
                is ChatViewModel.State.Loaded -> if (viewModel.channel is DomainForumChannel) {
                    ForumPosts(
                        channelId = viewModel.channelId,
                        onOpen = viewModel::openThread,
                        onNewPost = if (viewModel.canPostInForum) ({ showNewPost = true }) else null,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                    )
                } else {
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
                                    text = stringResource(
                                        if ((viewModel.channel as? DomainThreadChannel)?.locked == true) {
                                            R.string.chat_thread_locked
                                        } else R.string.chat_no_send_permission,
                                    ),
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

@DrawableRes
/** A channel's topic, when it has one */
fun channelTopic(channel: DomainChannel?): String? = when (channel) {
    is DomainTextChannel -> channel.topic
    is DomainAnnouncementChannel -> channel.topic
    is DomainForumChannel -> channel.topic
    else -> null
}?.takeIf { it.isNotBlank() }

/** [topic] rendered like message text: markdown, links, mentions */
@Composable
private fun rememberTopic(topic: String): AnnotatedString {
    val parser: SimpleAstParser = koinInject()
    return remember(topic) {
        render(nodes = parser.parse(topic, null), renderContext = MessageRenderContext(emptyMap())).toAnnotatedString()
    }
}

/** The whole topic, with its markdown, links and mentions */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopicSheet(channel: DomainChannel, topic: String, onDismiss: () -> Unit) {
    val rendered = rememberTopic(topic)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(painter = painterResource(channelIcon(channel)), contentDescription = null)
                Text(channel.name, style = MaterialTheme.typography.titleLarge)
            }
            Text(
                text = stringResource(R.string.chat_topic),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            MessageContent(text = rendered)
        }
    }
}

fun channelIcon(channel: DomainChannel?): Int = when (channel) {
    is DomainAnnouncementChannel -> R.drawable.ic_channel_announcements
    is DomainForumChannel -> R.drawable.ic_forum
    is DomainThreadChannel -> R.drawable.ic_thread
    is DomainVoiceChannel -> if (channel.isStage) R.drawable.ic_stage else R.drawable.ic_volume_up
    else -> R.drawable.ic_tag
}
