package tools.senko.opencord.ui.screens.mentions

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.FilledTonalButton
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import tools.senko.opencord.R
import tools.senko.opencord.domain.attachment.DomainPictureAttachment
import tools.senko.opencord.domain.attachment.DomainVideoAttachment
import tools.senko.opencord.domain.message.DomainMessage
import tools.senko.opencord.domain.message.DomainMessageRegular
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.components.attachment.AttachmentPicture
import tools.senko.opencord.ui.components.attachment.AttachmentVideo
import tools.senko.opencord.ui.components.embed.*
import tools.senko.opencord.ui.components.message.MessageAuthor
import tools.senko.opencord.ui.components.message.MessageAvatar
import tools.senko.opencord.ui.components.message.MessageContent
import tools.senko.opencord.ui.components.message.MessageRegular
import tools.senko.opencord.ui.components.message.reply.MessageReferenced
import tools.senko.opencord.ui.components.message.reply.MessageReferencedAuthor
import tools.senko.opencord.ui.components.message.reply.MessageReferencedContent
import tools.senko.opencord.ui.screens.home.panels.messagemenu.MessageMenu
import tools.senko.opencord.ui.util.*
import tools.senko.opencord.ui.viewmodel.MentionsViewModel
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun MentionsScreen(
    onBackClick: () -> Unit,
    /** A message was picked: go to the chat, which jumps to it */
    onOpenChat: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MentionsViewModel = koinViewModel(),
) {
    var messageMenuTarget by remember { mutableStateOf<Long?>(null) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    val filterMenuState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()


    if (messageMenuTarget != null) {
        MessageMenu(
            messageId = messageMenuTarget!!,
            onDismiss = { messageMenuTarget = null },
        )
    }

    if (filterMenuState.isVisible || filterMenuState.targetValue != SheetValue.Hidden) {
        ModalBottomSheet(
            sheetState = filterMenuState,
            onDismissRequest = {
                scope.launch {
                    filterMenuState.hide()
                }
            },
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 30.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_filter),
                        contentDescription = null,
                        modifier = Modifier.size(25.dp),
                    )

                    Text(
                        text = stringResource(R.string.mentions_filters),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Divider(thickness = 1.dp)

                val filterItems = remember(
                    viewModel.includeEveryone,
                    viewModel.includeRoles,
                    viewModel.includeAllServers,
                ) {
                    arrayOf(
                        Triple(R.string.mentions_filter_everyone, viewModel.includeEveryone, viewModel::toggleEveryone),
                        Triple(R.string.mentions_filter_roles, viewModel.includeRoles, viewModel::toggleRoles),
                        Triple(R.string.mentions_filter_all_servers, viewModel.includeAllServers, viewModel::toggleCurrentServer),
                    )
                }

                for ((name, isEnabled, onClick) in filterItems) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(onClick = onClick)
                            .padding(vertical = 2.dp)
                            .padding(start = 6.dp),
                    ) {
                        Text(
                            text = stringResource(name),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .weight(1f, fill = false),
                        )

                        Checkbox(
                            checked = isEnabled,
                            onCheckedChange = { onClick() },
                        )
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Recent mentions",
                            modifier = Modifier,
                        )

                        val serverName = if (!viewModel.includeAllServers && viewModel.currentGuildName != null) {
                            viewModel.currentGuildName ?: ""
                        } else {
                            "All servers"
                        }

                        AnimatedContent(
                            targetState = serverName,
                            transitionSpec = {
                                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Up) togetherWith slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Up)
                            },
                        ) {
                            Text(
                                text = serverName,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .alpha(ContentAlpha.medium)
                                    .offset(y = (-2).dp)
                                    .padding(bottom = 1.dp),
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.navigation_back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            scope.launch {
                                filterMenuState.show()
                            }
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_filter),
                            contentDescription = "Open mention filters",
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        modifier = modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection),
    ) { paddingValues ->
        val messages = viewModel.messages.collectAsLazyPagingItems()

        PullToRefreshBox(
            isRefreshing = messages.loadState.refresh == LoadState.Loading,
            onRefresh = messages::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(VoidablePaddingValues(paddingValues, bottom = false)),
        ) {
            LazyColumn(
                state = rememberLazyListState(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = CompositePaddingValues(
                    VoidablePaddingValues(paddingValues, top = false, left = false, right = false),
                    PaddingValues(
                        horizontal = 10.dp,
                        vertical = 4.dp,
                    ),
                ),
            ) {
                when (messages.loadState.refresh) {
                    LoadState.Loading -> {} // Handled by PullToRefreshBox
                    is LoadState.NotLoading -> {
                        if (messages.itemCount == 0 && messages.loadState.append.endOfPaginationReached) item {
                            MentionsMessage(
                                title = stringResource(R.string.mentions_empty_title),
                                text = stringResource(R.string.mentions_empty_text),
                                modifier = Modifier.fillParentMaxSize(),
                            )
                        }
                        items(
                            count = messages.itemCount,
                            key = messages.itemKey { it.id },
                        ) { index ->
                            val message = messages[index]
                            if (message != null) {
                                MentionsPageMessage(
                                    message = message,
                                    onClick = {
                                        viewModel.openMessage(message)
                                        onOpenChat()
                                    },
                                    onLongClick = { messageMenuTarget = message.id },
                                    modifier = Modifier.fillParentMaxWidth(),
                                )
                            }
                        }
                    }
                    is LoadState.Error -> item {
                        MentionsMessage(
                            title = stringResource(R.string.mentions_load_error),
                            onRetry = messages::retry,
                            modifier = Modifier.fillParentMaxSize(),
                        )
                    }
                }

                when (messages.loadState.append) {
                    LoadState.Loading -> item {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .wrapContentWidth(Alignment.CenterHorizontally),
                        )
                    }
                    is LoadState.Error -> item {
                        MentionsMessage(
                            title = stringResource(R.string.mentions_load_error),
                            onRetry = messages::retry,
                            modifier = Modifier.fillParentMaxWidth().padding(vertical = 16.dp),
                        )
                    }
                    else -> {}
                }
            }
        }
    }
}

@Composable
internal fun MentionsPageMessage(
    message: DomainMessage,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier,
) {
    when (message) {
        is DomainMessageRegular -> {
            Surface(
                modifier = modifier,
                shape = MaterialTheme.shapes.medium,
                tonalElevation = 1.dp,
            ) {
                MessageRegular(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    reply = message.isReply.ifComposable {
                        val referencedMessage = message.referencedMessage
                        if (referencedMessage != null) {
                            MessageReferenced(
                                avatar = {
                                    MessageAvatar(url = referencedMessage.author.avatarUrl)
                                },
                                author = {
                                    MessageReferencedAuthor(author = referencedMessage.author.displayName)
                                },
                                content = {
                                    MessageReferencedContent(
                                        text = referencedMessage.contentRendered,
                                    )
                                },
                            )
                        } else {
                            ProvideTextStyle(MaterialTheme.typography.bodySmall) {
                                Text(stringResource(R.string.message_reply_unknown))
                            }
                        }
                    },
                    avatar = {
                        MessageAvatar(url = message.author.avatarUrl)
                    },
                    author = {
                        MessageAuthor(
                            author = message.author.displayName,
                            timestamp = message.formattedTimestamp,
                            isEdited = message.isEdited,
                            isBot = message.author.bot,
                        )
                    },
                    content = {
                        MessageContent(
                            text = message.contentRendered,
                        )
                    },
                    embeds = message.embeds.ifNotEmptyComposable { embeds ->
                        val renderedEmbeds = if (message.isTwitterMultiImageMessage) listOf(embeds.first()) else embeds

                        for (embed in renderedEmbeds) key(embed) {
                            if (embed.isVideoOnlyEmbed) {
                                val video = embed.video!!
                                AttachmentVideo(
                                    url = video.proxyUrl!!,
                                    modifier = Modifier
                                        .heightIn(max = 400.dp)
                                        .aspectRatio(
                                            ratio = video.aspectRatio,
                                            matchHeightConstraintsFirst = true,
                                        ),
                                )
                            } else if (embed.isSpotifyEmbed) {
                                SpotifyEmbed(
                                    embedUrl = embed.spotifyEmbedUrl!!,
                                    isSpotifyTrack = embed.isSpotifyTrack,
                                    title = embed.title,
                                    description = embed.description,
                                    coverUrl = embed.thumbnail?.thumbnailUrl(192),
                                )
                            } else {
                                Embed(
                                    title = embed.title,
                                    url = embed.url,
                                    description = embed.description,
                                    color = embed.color,
                                    author = embed.author.ifNotNullComposable {
                                        EmbedAuthor(
                                            name = it.name,
                                            url = it.url,
                                            iconUrl = it.iconUrl,
                                        )
                                    },
                                    media = if (!message.isTwitterMultiImageMessage) {
                                        embed.image.ifNotNullComposable {
                                            AttachmentPicture(
                                                url = it.sizedUrl,
                                                width = it.width ?: 500,
                                                height = it.height ?: 500,
                                                modifier = Modifier
                                                    .heightIn(max = 400.dp),
                                            )
                                        } ?: embed.video.ifNotNullComposable {
                                            EmbedVideo(
                                                video = it,
                                                videoPublicUrl = embed.url,
                                                thumbnail = embed.thumbnail,
                                            )
                                        }
                                    } else {
                                        {
                                            @OptIn(ExperimentalLayoutApi::class)
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                                maxItemsInEachRow = 2,
                                                modifier = Modifier
                                                    .clip(MaterialTheme.shapes.small),
                                            ) {
                                                for ((i, twitterEmbed) in embeds.withIndex()) key(twitterEmbed.image) {
                                                    val image = twitterEmbed.image!!
                                                    val isLastRow = i >= embeds.size - 2 // needed or parent clipping breaks

                                                    OCImage(
                                                        url = image.sizedUrl,
                                                        size = OCSize(image.width ?: 500, image.height ?: 500),
                                                        contentScale = ContentScale.FillWidth,
                                                        modifier = Modifier
                                                            .fillMaxWidth(0.48f)
                                                            .heightIn(max = 350.dp)
                                                            .padding(bottom = if (isLastRow) 0.dp else 5.dp),
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    thumbnail = embed.thumbnail.ifNotNullComposable {
                                        AttachmentPicture(
                                            url = it.sizedUrl,
                                            width = it.width ?: 256,
                                            height = it.height ?: 256,
                                            modifier = Modifier
                                                .size(45.dp),
                                        )
                                    },
                                    fields = embed.fields.ifNotNullComposable {
                                        for (field in it) key(field) {
                                            EmbedField(
                                                name = field.name,
                                                value = field.value,
                                            )
                                        }
                                    },
                                    footer = embed.footer.ifNotNullComposable {
                                        EmbedFooter(
                                            text = it.text,
                                            iconUrl = it.displayUrl,
                                            timestamp = it.formattedTimestamp,
                                        )
                                    },
                                )
                            }
                        }
                    },
                    attachments = message.attachments.ifNotEmptyComposable { attachments ->
                        for (attachment in attachments) key(attachment) {
                            when (attachment) {
                                is DomainPictureAttachment -> {
                                    AttachmentPicture(
                                        modifier = Modifier
                                            .heightIn(max = 250.dp),
                                        url = attachment.previewUrl,
                                        width = attachment.width,
                                        height = attachment.height,
                                    )
                                }
                                is DomainVideoAttachment -> {
                                    AttachmentVideo(url = attachment.url)
                                }
                                else -> {}
                            }
                        }
                    },
                )
            }
        }
        else -> {}
    }
}

/** A centered note in the mentions list: empty, or failed with a way to retry */
@Composable
internal fun MentionsMessage(
    title: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (text != null) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (onRetry != null) {
            FilledTonalButton(onClick = onRetry) {
                Text(stringResource(R.string.action_retry))
            }
        }
    }
}
