package tools.senko.opencord.ui.screens.home.panels.chat

import tools.senko.opencord.rest.service.DiscordCdnServiceImpl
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
import androidx.compose.ui.text.AnnotatedString
import org.koin.compose.koinInject
import tools.senko.opencord.store.DomainRelationship
import tools.senko.opencord.store.RelationshipStore
import tools.senko.opencord.ui.components.attachment.explicitBlur
import tools.senko.opencord.ui.components.attachment.isGifUrl
import tools.senko.opencord.ui.util.LocalChatDisplay
import tools.senko.opencord.ui.util.rememberChatDisplay
import tools.senko.opencord.domain.message.DomainComponent
import tools.senko.opencord.domain.message.DomainInteractionInfo

@Composable
fun ChatLoaded(
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier,
    onUsernameClicked: ((userId: Long) -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    var messageMenuTarget by remember { mutableStateOf<Long?>(null) }
    val mediaViewer = LocalMediaViewer.current
    val interactionStates by viewModel.interactionStates.collectAsState()
    // Discord's display settings and the app's own, for every message below
    val display = rememberChatDisplay()
    val relationshipStore: RelationshipStore = koinInject()
    val relationships by relationshipStore.relationships.collectAsState()

    /** Whether media Discord flagged as explicit in [message] is blurred, per the content filter */
    fun blurExplicit(message: DomainMessageRegular): Boolean = display.blurExplicit(
        isDirectMessage = viewModel.isDirectMessage,
        authorIsFriend = relationships[message.author.id]?.type == DomainRelationship.Type.Friend,
    )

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

    CompositionLocalProvider(LocalChatDisplay provides display) {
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
                    if (item.showDaySeparator) {
                        val timestamp = item.message.timestamp
                        ChatDaySeparator(remember(timestamp) { Timestamp.getDayLabel(timestamp) })
                    }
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

                            val explicit = blurExplicit(message)
                            val openProfile = {
                                onUsernameClicked?.invoke(message.author.id)
                                profileUserId = message.author.id
                            }
                            MessageRegular(
                                compact = display.compact,
                                onLongClick = { messageMenuTarget = message.id },
                                modifier = Modifier
                                    .fillMaxWidth(),
                                mentioned = item.meMentioned,
                                highlighted = viewModel.highlightedMessageId == message.id,
                                topMerged = item.topMerged,
                                bottomMerged = item.bottomMerged,
                                reply = (message.isReply.ifComposable {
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
                                }) ?: interactionHeader(message.interaction),
                                avatar = if (item.topMerged || display.compact) null else { ->
                                    MessageAvatar(
                                        url = message.author.avatarUrl,
                                        modifier = Modifier.clickable { profileUserId = message.author.id },
                                    )
                                },
                                author = if (item.topMerged || display.compact) null else { ->
                                    MessageAuthor(
                                        author = message.author.displayName,
                                        timestamp = message.formattedTimestamp,
                                        isEdited = message.isEdited,
                                        isBot = message.author.bot,
                                        onAuthorClick = openProfile,
                                    )
                                },
                                content = run {
                                    // A link to a picture is hidden under the picture, unless the
                                    // picture itself isn't shown
                                    val showText = message.contentRendered.isNotEmpty() &&
                                        (display.showMediaLinks || !message.isOnlyMediaLink ||
                                            !display.renderEmbeds || !display.inlineEmbedMedia)
                                    val forward = message.forward
                                    val poll = message.poll
                                    // Invite links get a card each, like Discord's (a few at most)
                                    val invites = remember(message.content) {
                                        DiscordLinks.inviteCodes(message.content).take(MAX_INVITE_CARDS)
                                    }
                                    val thinking = message.isLoading && !showText
                                    if (!display.compact && !showText && !thinking && forward == null && message.stickers.isEmpty() && poll == null && invites.isEmpty()) null
                                    else { ->
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (display.compact) {
                                                // The time and name start the text, or stand alone
                                                val header = rememberCompactHeader(
                                                    time = remember(message.timestamp) { Timestamp.getFormattedTime(message.timestamp) },
                                                    author = message.author.displayName,
                                                    isBot = message.author.bot,
                                                    onAuthorClick = openProfile,
                                                )
                                                val edited = if (message.isEdited && showText) rememberCompactEditedMark() else null
                                                MessageContent(
                                                    text = if (showText) message.contentRendered else AnnotatedString(""),
                                                    prefix = header,
                                                    suffix = edited,
                                                )
                                            } else if (showText) {
                                                MessageContent(text = message.contentRendered)
                                            }
                                            if (thinking) MessageThinking(message.author.displayName)
                                            if (forward != null) MessageForward(forward, message.forwardRendered)
                                            if (message.stickers.isNotEmpty()) MessageStickers(message.stickers)
                                            if (poll != null) {
                                                MessagePoll(poll, onVote = { viewModel.votePoll(message.id, it) })
                                            }
                                            for (code in invites) key(code) { InviteCard(code) }
                                        }
                                    }
                                },
                                embeds = message.embeds
                                    // Discord's "show embeds" hides them all; "show media from links"
                                    // hides those that are only a picture or video
                                    .takeIf { display.renderEmbeds }
                                    ?.filter { display.inlineEmbedMedia || !(it.isMediaOnly || it.isVideoOnlyEmbed) }
                                    ?.ifNotEmptyComposable { embeds ->
                                    val renderedEmbeds = if (message.isTwitterMultiImageMessage) listOf(embeds.first()) else embeds

                                    for (embed in renderedEmbeds) key(embed) {
                                        val embedExplicit = explicit && embed.isExplicit
                                        if (embed.isGifv && embed.video != null) {
                                            EmbedGifv(
                                                video = embed.video,
                                                thumbnail = embed.thumbnail,
                                                explicit = embedExplicit,
                                                onLongClick = { messageMenuTarget = message.id },
                                            )
                                        } else if (embed.isVideoOnlyEmbed) {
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
                                                url = media.previewUrl(display.previewMaxSide),
                                                width = media.width ?: 500,
                                                height = media.height ?: 500,
                                                modifier = Modifier.heightIn(max = 400.dp),
                                                viewerUrl = media.url,
                                                onClick = { openMedia(message, media.url) },
                                                onLongClick = { messageMenuTarget = message.id },
                                                isGif = isGifUrl(media.url),
                                                explicit = embedExplicit,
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
                                                media = if (!display.inlineEmbedMedia) {
                                                    null
                                                } else if (!message.isTwitterMultiImageMessage) {
                                                    embed.image.ifNotNullComposable {
                                                        AttachmentPicture(
                                                            url = it.previewUrl(display.previewMaxSide),
                                                            width = it.width ?: 500,
                                                            height = it.height ?: 500,
                                                            modifier = Modifier
                                                                .heightIn(max = 400.dp),
                                                            isGif = isGifUrl(it.url),
                                                            explicit = embedExplicit,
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

                                                                // Two to a row: half the screen's worth of pixels is plenty
                                                                val gridSide = display.scaled(TWITTER_GRID_SIDE)
                                                                val (gridWidth, gridHeight) = DiscordCdnServiceImpl.previewSize(
                                                                    image.width ?: 500, image.height ?: 500, gridSide,
                                                                )
                                                                OCImage(
                                                                    url = image.thumbnailUrl(gridSide),
                                                                    size = OCSize(gridWidth, gridHeight),
                                                                    contentScale = ContentScale.FillWidth,
                                                                    modifier = Modifier
                                                                        .fillMaxWidth(0.48f)
                                                                        .heightIn(max = 350.dp)
                                                                        .padding(bottom = if (isLastRow) 0.dp else 5.dp)
                                                                        .explicitBlur(explicit && twitterEmbed.isExplicit),
                                                                )
                                                            }
                                                        }
                                                    }
                                                },
                                                thumbnail = embed.thumbnail.takeIf { display.inlineEmbedMedia }.ifNotNullComposable {
                                                    // Shown at 45dp, so a small copy is asked for
                                                    val (thumbWidth, thumbHeight) = DiscordCdnServiceImpl.previewSize(
                                                        it.width ?: EMBED_THUMBNAIL_SIDE, it.height ?: EMBED_THUMBNAIL_SIDE, EMBED_THUMBNAIL_SIDE,
                                                    )
                                                    AttachmentPicture(
                                                        url = it.thumbnailUrl(EMBED_THUMBNAIL_SIDE),
                                                        width = thumbWidth,
                                                        height = thumbHeight,
                                                        modifier = Modifier
                                                            .size(45.dp),
                                                        explicit = embedExplicit,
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
                                        // Discord's "show attachments": off, pictures and videos are files
                                        val asFile = !display.inlineAttachmentMedia &&
                                            (attachment is DomainPictureAttachment || attachment is DomainVideoAttachment)
                                        if (asFile) {
                                            AttachmentFile(
                                                url = attachment.url,
                                                filename = attachment.filename,
                                                size = attachment.size,
                                            )
                                        } else when (attachment) {
                                            is DomainPictureAttachment -> {
                                                AttachmentPicture(
                                                    modifier = Modifier
                                                        .heightIn(max = 400.dp),
                                                    url = attachment.previewUrl(display.previewMaxSide),
                                                    width = attachment.width,
                                                    height = attachment.height,
                                                    viewerUrl = attachment.url,
                                                    onClick = { openMedia(message, attachment.url) },
                                                    onLongClick = { messageMenuTarget = message.id },
                                                    isGif = isGifUrl(attachment.url, attachment.type),
                                                    explicit = explicit && attachment.isExplicit,
                                                )
                                            }
                                            is DomainVideoAttachment -> {
                                                AttachmentVideoPreview(
                                                    proxyUrl = attachment.proxyUrl,
                                                    width = attachment.width,
                                                    height = attachment.height,
                                                    onClick = { openMedia(message, attachment.url) },
                                                    onLongClick = { messageMenuTarget = message.id },
                                                    explicit = explicit && attachment.isExplicit,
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
                                components = if (message.components.isEmpty() && !message.isEphemeral) null else { ->
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (message.components.isNotEmpty()) {
                                            MessageComponents(
                                                messageId = message.id,
                                                components = message.components,
                                                states = interactionStates,
                                                onButton = { viewModel.pressButton(message, it) },
                                                onSelect = { select, values -> viewModel.select(message, select, values) },
                                                onOpenMedia = { openMedia(message, it) },
                                                onLongClick = { messageMenuTarget = message.id },
                                            )
                                        }
                                        if (message.isEphemeral) {
                                            MessageEphemeralNote(onDismiss = { viewModel.dismissEphemeral(message.id) })
                                        }
                                    }
                                },
                                reactions = messageReactions?.takeIf { display.renderReactions }?.ifNotEmptyComposable { reactions ->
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
                                                            animate = display.animateEmoji,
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
}

private val TYPING_INDICATOR_HEIGHT = 20.dp

/** How many items from the top of the loaded messages to start fetching older ones */
private const val LOAD_OLDER_THRESHOLD = 10

/** Longest side, in pixels, asked for an embed's small thumbnail (drawn at 45dp) */
private const val EMBED_THUMBNAIL_SIDE = 160

/** Longest side, in pixels, asked for each picture of a two-column Twitter grid */
private const val TWITTER_GRID_SIDE = 640

/** How far up (in items) the list has to be scrolled before the jump button shows */
private const val JUMP_BUTTON_THRESHOLD = 8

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
    val fromComponents = components.componentMedia()
        .map { ViewerMedia(it.url, isVideo = it.isVideo, it.width ?: 0, it.height ?: 0, filename = null, previewUrl = it.proxyUrl) }
    return fromAttachments + fromEmbeds + fromComponents
}

/** Pictures in a bot's layout components (galleries and thumbnails), in order */
private fun List<DomainComponent>.componentMedia(): List<DomainComponent.Media> = flatMap { component ->
    when (component) {
        is DomainComponent.Thumbnail -> listOf(component.media)
        is DomainComponent.MediaGallery -> component.items.map { it.media }
        is DomainComponent.Container -> component.children.componentMedia()
        is DomainComponent.Section -> component.children.componentMedia() +
            listOfNotNull(component.accessory).componentMedia()
        else -> emptyList()
    }
}

/** "X used /command" above a bot's answer to a slash command */
private fun interactionHeader(info: DomainInteractionInfo?): (@Composable () -> Unit)? {
    val command = info?.command ?: return null
    return {
        MessageReferenced(
            avatar = { MessageAvatar(url = info.avatarUrl) },
            author = { MessageReferencedAuthor(author = info.userName) },
            content = {
                Text(
                    text = stringResource(R.string.message_used_command, "/$command"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            },
        )
    }
}

/** Invite cards shown for one message, however many invite links it has */
private const val MAX_INVITE_CARDS = 3
