package tools.senko.opencord.ui.screens.home.panels.chat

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
    val listState = rememberLazyListState() // TODO: scroll to target message if jumping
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
    val messageCount = viewModel.sortedMessages.size
    LaunchedEffect(messageCount) {
        val wasAtBottom = listState.firstVisibleItemIndex == 0
        snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it == messageCount }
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

    if (messageMenuTarget != null) {
        MessageMenu(
            messageId = messageMenuTarget!!,
            onDismiss = { messageMenuTarget = null },
        )
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        reverseLayout = true,
    ) {
        items(
            items = viewModel.sortedMessages,
            key = { it.message.id },
            contentType = { it.message::class },
        ) { item ->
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
                        topMerged = item.topMerged,
                        bottomMerged = item.bottomMerged,
                        reply = message.isReply.ifComposable {
                            if (message.referencedMessage != null) {
                                MessageReferenced(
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
                            MessageAvatar(url = message.author.avatarUrl)
                        },
                        author = if (item.topMerged) null else { ->
                            MessageAuthor(
                                author = message.author.displayName,
                                timestamp = message.formattedTimestamp,
                                isEdited = message.isEdited,
                                isBot = message.author.bot,
                                onAuthorClick = { onUsernameClicked?.invoke(message.author.id) },
                            )
                        },
                        content = if (!SHOW_MEDIA_LINKS && message.isOnlyMediaLink) null else {
                            message.contentRendered.ifNotEmptyComposable {
                                MessageContent(
                                    text = message.contentRendered,
                                )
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
                                        onClick = { openMedia(message, media.url) },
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
                                            url = attachment.proxyUrl,
                                            width = attachment.width,
                                            height = attachment.height,
                                            onClick = { openMedia(message, attachment.url) },
                                        )
                                    }
                                    is DomainVideoAttachment -> {
                                        AttachmentVideoPreview(
                                            proxyUrl = attachment.proxyUrl,
                                            onClick = { openMedia(message, attachment.url) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 400.dp)
                                                .aspectRatio(
                                                    ratio = attachment.width.toFloat() / attachment.height.coerceAtLeast(1).toFloat(),
                                                    matchHeightConstraintsFirst = true,
                                                ),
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
                // TODO: render other message types
                else -> {}
            }
        }
    }
}

/**
 * Whether a message that's only a link to embedded media (a picture or GIF) still shows
 * the link. Off like in the official client; meant to become a setting.
 */
private const val SHOW_MEDIA_LINKS = false

/** The message's pictures and videos (attachments and media embeds), for the media viewer */
private fun DomainMessageRegular.viewerMedia(): List<ViewerMedia> {
    val fromAttachments = attachments.mapNotNull {
        when (it) {
            is DomainPictureAttachment -> ViewerMedia(it.url, isVideo = false, it.width, it.height, it.filename)
            is DomainVideoAttachment -> ViewerMedia(it.url, isVideo = true, it.width, it.height, it.filename)
            else -> null
        }
    }
    val fromEmbeds = embeds
        .filter { it.isMediaOnly && !it.isVideoOnlyEmbed }
        .mapNotNull { it.image ?: it.thumbnail }
        .map { ViewerMedia(it.url, isVideo = false, it.width ?: 0, it.height ?: 0, filename = null) }
    return fromAttachments + fromEmbeds
}
