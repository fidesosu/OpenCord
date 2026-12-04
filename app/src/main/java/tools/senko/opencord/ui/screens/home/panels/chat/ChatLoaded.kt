package tools.senko.opencord.ui.screens.home.panels.chat

import tools.senko.opencord.ui.components.InviteCard
import tools.senko.opencord.util.DiscordLinks
import tools.senko.opencord.domain.emoji.DomainEmoji
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import tools.senko.opencord.domain.message.DomainMessageMemberJoin
import tools.senko.opencord.domain.message.DomainMessageSystem
import tools.senko.opencord.ui.screens.profile.UserProfileSheet
import androidx.compose.foundation.clickable
import tools.senko.opencord.domain.message.DomainMessage
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import kotlinx.coroutines.launch
import tools.senko.opencord.util.Timestamp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import tools.senko.opencord.ui.components.attachment.AttachmentVideoPreview

import tools.senko.opencord.ui.screens.media.ViewerMedia

import tools.senko.opencord.ui.screens.media.MediaViewerData

import tools.senko.opencord.ui.screens.media.LocalMediaViewer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.first
import tools.senko.opencord.R
import tools.senko.opencord.domain.attachment.DomainPictureAttachment
import tools.senko.opencord.domain.attachment.DomainFileAttachment
import tools.senko.opencord.ui.components.attachment.AttachmentFile
import tools.senko.opencord.domain.attachment.DomainVideoAttachment
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji
import tools.senko.opencord.domain.emoji.DomainUnknownEmoji
import tools.senko.opencord.domain.message.DomainMessageRegular
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.components.attachment.AttachmentPicture
import tools.senko.opencord.ui.components.attachment.AttachmentVideo
import tools.senko.opencord.ui.components.embed.*
import tools.senko.opencord.ui.components.message.*
import tools.senko.opencord.ui.components.message.reply.MessageReferenced
import tools.senko.opencord.ui.components.message.reply.MessageReferencedAuthor
import tools.senko.opencord.ui.components.message.reply.MessageReferencedContent
import tools.senko.opencord.ui.screens.home.panels.messagemenu.MessageMenu
import tools.senko.opencord.ui.util.ifComposable
import tools.senko.opencord.ui.util.ifNotEmptyComposable
import tools.senko.opencord.ui.util.ifNotNullComposable
import tools.senko.opencord.ui.util.toUnsafeImmutableList
import tools.senko.opencord.ui.viewmodel.ChatViewModel

@Composable
fun ChatLoaded(
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier,
    onUsernameClicked: ((userId: Long) -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    var messageMenuTarget by remember { mutableStateOf<Long?>(null) }
    val mediaViewer = LocalMediaViewer.current

    /** Opens the viewer on [url], with all of the message's media to swipe through */
    fun openMedia(message: DomainMessageRegular, url: String) {
        val media = message.viewerMedia()
        val index = media.indexOfFirst { it.url == url }.coerceAtLeast(0)
        if (media.isNotEmpty()) mediaViewer(MediaViewerData(media, index))
    }

    // Follow new messages while looking at the newest ones. The list keeps its position by
    // key, so a message added at the bottom would otherwise appear just below the screen.
    // Wait until the list has laid out the new item, or the scroll is undone by that.
    // Keyed on the newest message, so loading older messages at the top doesn't trigger it.
    val newestMessageId = viewModel.sortedMessages.firstOrNull()?.message?.id
    LaunchedEffect(newestMessageId) {
        val wasAtBottom = listState.firstVisibleItemIndex == 0
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.any { it.key == newestMessageId } || listState.firstVisibleItemIndex > 0 }
            .first { it }
        if (wasAtBottom || listState.firstVisibleItemIndex <= 1) {
            listState.animateScrollToItem(0)
        }
    }

    // Mark the channel read while its newest message is on screen and the app is in front
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow {
                val atBottom = listState.firstVisibleItemIndex == 0
                if (atBottom) viewModel.sortedMessages.firstOrNull()?.message?.id else null
            }.collect { newestId ->
                if (newestId != null) viewModel.markRead()
            }
        }
    }

    var threadFor by remember { mutableStateOf<DomainMessage?>(null) }
    var profileUserId by remember { mutableStateOf<Long?>(null) }
    var reactionDetails by remember { mutableStateOf<Pair<DomainMessage, DomainEmoji>?>(null) }
    reactionDetails?.let { (message, emoji) ->
        ReactionUsersSheet(
            channelId = message.channelId,
            messageId = message.id,
            emoji = emoji,
            onUserClick = {
                reactionDetails = null
                profileUserId = it
            },
            onDismiss = { reactionDetails = null },
        )
    }
    profileUserId?.let { userId ->
        UserProfileSheet(
            userId = userId,
            guildId = viewModel.guildId.takeIf { it > 0 },
            onDismiss = { profileUserId = null },
        )
    }
    threadFor?.let { message ->
        CreateThreadDialog(
            title = stringResource(R.string.threads_create),
            initialName = message.content.lineSequence().firstOrNull().orEmpty().take(40),
            withMessage = false,
            onConfirm = { name, _ ->
                threadFor = null
                viewModel.createThread(message.id, name)
            },
            onDismiss = { threadFor = null },
        )
    }

    if (messageMenuTarget != null) {
        MessageMenu(
            messageId = messageMenuTarget!!,
            onDismiss = { messageMenuTarget = null },
            onCreateThread = { threadFor = it },
        )
    }

    // Fetch older messages a little before reaching the top of what's loaded
    LaunchedEffect(viewModel) {
        snapshotFlow {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= listState.layoutInfo.totalItemsCount - LOAD_OLDER_THRESHOLD
        }.collect { nearTop -> if (nearTop) viewModel.loadOlder() }
    }

    val coroutineScope = rememberCoroutineScope()

    // Jumping to a message (e.g. the one replied to): bring it to the middle of the screen.
    // In a reversed list the offset counts up from the bottom edge.
    val scrollRequest = viewModel.scrollRequest
    LaunchedEffect(scrollRequest) {
        if (scrollRequest == null) return@LaunchedEffect
        val viewport = listState.layoutInfo.viewportSize.height
        listState.animateScrollToItem(scrollRequest, scrollOffset = -viewport / 2)
        viewModel.consumeScrollRequest()
    }
    val showJumpToPresent by remember {
        derivedStateOf { listState.firstVisibleItemIndex > JUMP_BUTTON_THRESHOLD }
    }

    Box(modifier = modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            reverseLayout = true,
            // Room for the typing indicator, which is drawn over the bottom of the list
            contentPadding = PaddingValues(bottom = TYPING_INDICATOR_HEIGHT),
        ) {
            items(
                items = viewModel.sortedMessages,
                key = { item -> item.message.id },
                contentType = { item -> item.message::class },
            ) { item ->
                Column {
                    if (item.showDaySeparator) ChatDaySeparator(Timestamp.getDayLabel(item.message.timestamp))
                    if (item.isFirstUnread) ChatNewMessagesDivider()
                    when (val message = item.message) {
                        is DomainMessageRegular -> {
                            val messageReactions by remember(item) {
                                derivedStateOf {
                                    item.reactions.values
                                        .sortedBy { it.reactionOrder }
                                        .toUnsafeImmutableList()
                                        .takeIf { it.isNotEmpty() }
                                }
                            }

                            MessageRegular(
                                onLongClick = { messageMenuTarget = message.id },
                                modifier = Modifier
                                    .fillMaxWidth(),
                                mentioned = item.meMentioned,
                                highlighted = viewModel.highlightedMessageId == message.id,
                                topMerged = item.topMerged,
                                bottomMerged = item.bottomMerged,
                                reply = message.isReply.ifComposable {
                                    if (message.referencedMessage != null) {
                                        MessageReferenced(
                                            onClick = { viewModel.jumpToMessage(message.referencedMessage.id) },
                                            avatar = {
                                                MessageAvatar(url = message.referencedMessage.author.avatarUrl)
                                            },
                                            author = {
                                                MessageReferencedAuthor(author = message.referencedMessage.author.displayName)
                                            },
                                            content = message.referencedMessage.contentRendered.ifNotEmptyComposable {
                                                MessageReferencedContent(
                                                    text = message.referencedMessage.contentRendered,
                                                )
                                            },
                                        )
                                    } else {
                                        ProvideTextStyle(MaterialTheme.typography.bodySmall) {
                                            Text(stringResource(R.string.message_reply_unknown))
                                        }
                                    }
                                },
                                avatar = if (item.topMerged) null else { ->
                                    MessageAvatar(
                                        url = message.author.avatarUrl,
                                        modifier = Modifier.clickable { profileUserId = message.author.id },
                                    )
                                },
                                author = if (item.topMerged) null else { ->
                                    MessageAuthor(
                                        author = message.author.displayName,
                                        timestamp = message.formattedTimestamp,
                                        isEdited = message.isEdited,
                                        isBot = message.author.bot,
                                        onAuthorClick = {
                                            onUsernameClicked?.invoke(message.author.id)
                                            profileUserId = message.author.id
                                        },
                                    )
                                },
                                content = run {
                                    val showText = message.contentRendered.isNotEmpty() &&
                                        (SHOW_MEDIA_LINKS || !message.isOnlyMediaLink)
                                    val forward = message.forward
                                    val poll = message.poll
                                    // Invite links get a card each, like Discord's (a few at most)
                                    val invites = remember(message.content) {
                                        DiscordLinks.inviteCodes(message.content).take(MAX_INVITE_CARDS)
                                    }
                                    if (!showText && forward == null && message.stickers.isEmpty() && poll == null && invites.isEmpty()) null
                                    else { ->
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (showText) MessageContent(text = message.contentRendered)
                                            if (forward != null) MessageForward(forward, message.forwardRendered)
                                            if (message.stickers.isNotEmpty()) MessageStickers(message.stickers)
                                            if (poll != null) {
                                                MessagePoll(poll, onVote = { viewModel.votePoll(message.id, it) })
                                            }
                                            for (code in invites) key(code) { InviteCard(code) }
                                        }
                                    }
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
                                        } else if (embed.isMediaOnly && (embed.image ?: embed.thumbnail) != null) {
                                            val media = (embed.image ?: embed.thumbnail)!!
                                            AttachmentPicture(
                                                url = media.sizedUrl,
                                                width = media.width ?: 500,
                                                height = media.height ?: 500,
                                                modifier = Modifier.heightIn(max = 400.dp),
                                                viewerUrl = media.url,
                                                onClick = { openMedia(message, media.url) },
                                                onLongClick = { messageMenuTarget = message.id },
                                            )
                                        } else if (embed.isSpotifyEmbed) {
                                            SpotifyEmbed(
                                                embedUrl = embed.spotifyEmbedUrl!!,
                                                isSpotifyTrack = embed.isSpotifyTrack,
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
                                                        .heightIn(max = 400.dp),
                                                    url = attachment.previewUrl,
                                                    width = attachment.width,
                                                    height = attachment.height,
                                                    viewerUrl = attachment.url,
                                                    onClick = { openMedia(message, attachment.url) },
                                                    onLongClick = { messageMenuTarget = message.id },
                                                )
                                            }
                                            is DomainVideoAttachment -> {
                                                AttachmentVideoPreview(
                                                    proxyUrl = attachment.proxyUrl,
                                                    onClick = { openMedia(message, attachment.url) },
                                                    onLongClick = { messageMenuTarget = message.id },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(max = 400.dp)
                                                        .aspectRatio(
                                                            ratio = attachment.width.toFloat() / attachment.height.coerceAtLeast(1).toFloat(),
                                                            matchHeightConstraintsFirst = true,
                                                        ),
                                                )
                                            }
                                            is DomainFileAttachment -> {
                                                AttachmentFile(
                                                    url = attachment.url,
                                                    filename = attachment.filename,
                                                    size = attachment.size,
                                                )
                                            }
                                            else -> {}
                                        }
                                    }
                                },
                                reactions = messageReactions?.ifNotEmptyComposable { reactions ->
                                    for (reaction in reactions) {
                                        key(reaction.emoji.identifier) {
                                            MessageReaction(
                                                onClick = {
                                                    viewModel.reactToMessage(message.id, reaction.emoji)
                                                },
                                                onLongClick = { reactionDetails = message to reaction.emoji },
                                                count = reaction.count,
                                                meReacted = reaction.meReacted,
                                            ) {
                                                when (reaction.emoji) {
                                                    is DomainUnicodeEmoji -> {
                                                        Text(
                                                            text = reaction.emoji.emoji,
                                                            fontSize = 16.sp,
                                                        )
                                                    }
                                                    is DomainGuildEmoji -> {
                                                        OCImage(
                                                            url = reaction.emoji.url,
                                                            size = OCSize(64, 64),
                                                            modifier = Modifier
                                                                .size(18.dp),
                                                        )
                                                    }
                                                    is DomainUnknownEmoji -> {}
                                                }
                                            }
                                        }
                                    }
                                },
                            )
                        }
                        is DomainMessageMemberJoin -> {
                            ChatSystemMessage(
                                text = stringResource(R.string.chat_member_joined, message.author.displayName),
                                timestamp = message.formattedTimestamp,
                            )
                        }
                        is DomainMessageSystem -> {
                            ChatSystemMessage(
                                text = systemMessageText(message),
                                timestamp = message.formattedTimestamp,
                                icon = systemMessageIcon(message),
                            )
                        }
                        else -> {}
                    }
                }
            }

            // The top of the list (reverse layout: last item)
            if (viewModel.reachedStart) {
                item(key = "CHAT_BEGINNING", contentType = "CHAT_BEGINNING") {
                    ChatBeginning(
                        channelName = viewModel.channelName,
                        isDirectMessage = viewModel.isDirectMessage,
                    )
                }
            } else if (viewModel.sortedMessages.isNotEmpty()) {
                item(key = "CHAT_LOAD_OLDER", contentType = "CHAT_LOAD_OLDER") {
                    ChatLoadOlderRow(
                        failed = viewModel.loadOlderFailed,
                        onRetry = viewModel::loadOlder,
                    )
                }
            }
        }

        ChatTypingIndicator(
            names = viewModel.typingUsers,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(TYPING_INDICATOR_HEIGHT),
        )

        ChatJumpToPresentButton(
            visible = showJumpToPresent,
            onClick = {
                coroutineScope.launch {
                    // Jump most of the way so a long history doesn't take seconds to scroll
                    if (listState.firstVisibleItemIndex > 15) listState.scrollToItem(15)
                    listState.animateScrollToItem(0)
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        )
    }
}

private val TYPING_INDICATOR_HEIGHT = 20.dp

/** How many items from the top of the loaded messages to start fetching older ones */
private const val LOAD_OLDER_THRESHOLD = 10

/** How far up (in items) the list has to be scrolled before the jump button shows */
private const val JUMP_BUTTON_THRESHOLD = 8

/**
 * Whether a message that's only a link to embedded media (a picture or GIF) still shows
 * the link. Off like in the official client; meant to become a setting.
 */
private const val SHOW_MEDIA_LINKS = false

/** The message's pictures and videos (attachments and media embeds), for the media viewer */
private fun DomainMessageRegular.viewerMedia(): List<ViewerMedia> {
    val fromAttachments = attachments.mapNotNull {
        when (it) {
            is DomainPictureAttachment -> ViewerMedia(it.url, isVideo = false, it.width, it.height, it.filename, previewUrl = it.previewUrl)
            is DomainVideoAttachment -> ViewerMedia(it.url, isVideo = true, it.width, it.height, it.filename)
            else -> null
        }
    }
    val fromEmbeds = embeds
        .filter { it.isMediaOnly && !it.isVideoOnlyEmbed }
        .mapNotNull { it.image ?: it.thumbnail }
        .map { ViewerMedia(it.url, isVideo = false, it.width ?: 0, it.height ?: 0, filename = null, previewUrl = it.sizedUrl) }
    return fromAttachments + fromEmbeds
}

/** Invite cards shown for one message, however many invite links it has */
private const val MAX_INVITE_CARDS = 3
