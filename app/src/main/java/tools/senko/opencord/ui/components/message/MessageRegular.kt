package tools.senko.opencord.ui.components.message

import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import tools.senko.opencord.ui.components.message.reply.MessageReplyBranch

@Composable
fun MessageRegular(
    modifier: Modifier = Modifier,
    mentioned: Boolean = false,
    /** Briefly true after jumping to this message */
    highlighted: Boolean = false,
    topMerged: Boolean = false,
    bottomMerged: Boolean = false,
    shape: Shape = MaterialTheme.shapes.large,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    reply: (@Composable () -> Unit)? = null,
    avatar: (@Composable () -> Unit)? = null,
    author: (@Composable () -> Unit)? = null,
    content: (@Composable () -> Unit)? = null,
    attachments: (@Composable () -> Unit)? = null,
    embeds: (@Composable () -> Unit)? = null,
    /** A bot's buttons, selects and layout components, and the ephemeral note */
    components: (@Composable () -> Unit)? = null,
    reactions: (@Composable () -> Unit)? = null,
    /**
     * Discord's compact mode: no avatar column, and [content] starts with the time and name
     * itself (see [rememberCompactHeader]); [avatar] and [author] are ignored
     */
    compact: Boolean = false,
) {
    // Discord's mention yellow: a tint behind the message and a bar on its left edge
    val mentionColor = MentionHighlight
    val highlight by animateColorAsState(
        targetValue = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = tween(if (highlighted) 150 else 900),
        label = "highlight",
    )

    Box(
        modifier = modifier
            .clip(shape)
            .combinedClickable(
                enabled = onClick != null || onLongClick != null,
                onClick = { onClick?.invoke() },
                onLongClick = onLongClick,
            )
            .drawBehind {
                if (mentioned) {
                    drawRect(mentionColor.copy(alpha = 0.12f))
                    drawRect(mentionColor, size = Size(2.dp.toPx(), size.height))
                }
                drawRect(highlight)
            },
    ) {
        if (compact) {
            MessageCompactBody(
                topMerged = topMerged,
                bottomMerged = bottomMerged,
                reply = reply,
                content = content,
                attachments = attachments,
                embeds = embeds,
                components = components,
                reactions = reactions,
            )
            return@Box
        }
        Column(
            modifier = Modifier
                .wrapContentHeight()
                .padding(
                    start = 8.dp,
                    top = if (!topMerged) 8.dp else 2.dp,
                    end = 8.dp,
                    bottom = if (!bottomMerged) 8.dp else 2.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (reply != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    MessageReplyBranch(
                        modifier = Modifier
                            .padding(start = 20.dp)
                            .width(24.dp)
                            .fillMaxHeight(0.5f),
                    )
                    reply()
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                if (avatar != null) {
                    Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        avatar()
                    }
                } else {
                    Spacer(modifier = Modifier.width(40.dp))
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (author != null) {
                            author()
                        }
                        if (content != null) {
                            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                                content()
                            }
                        }
                    }
                    if (attachments != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(0.9f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            attachments()
                        }
                    }
                    if (embeds != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(0.9f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            embeds()
                        }
                    }
                    if (components != null) {
                        Column(modifier = Modifier.fillMaxWidth(0.95f)) {
                            components()
                        }
                    }
                    if (reactions != null) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            reactions()
                        }
                    }
                }
            }
        }
    }
}

/** The compact layout: everything in one column, the reply and the extras indented slightly */
@Composable
private fun MessageCompactBody(
    topMerged: Boolean,
    bottomMerged: Boolean,
    reply: (@Composable () -> Unit)?,
    content: (@Composable () -> Unit)?,
    attachments: (@Composable () -> Unit)?,
    embeds: (@Composable () -> Unit)?,
    components: (@Composable () -> Unit)?,
    reactions: (@Composable () -> Unit)?,
) {
    Column(
        modifier = Modifier
            .wrapContentHeight()
            .padding(
                start = 12.dp,
                top = if (!topMerged) 4.dp else 1.dp,
                end = 8.dp,
                bottom = if (!bottomMerged) 4.dp else 1.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (reply != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                MessageReplyBranch(
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .width(16.dp)
                        .fillMaxHeight(0.5f),
                )
                reply()
            }
        }
        if (content != null) {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                content()
            }
        }
        // Media and the like start under the text, past the time
        val extrasModifier = Modifier.padding(start = CompactExtrasIndent)
        if (attachments != null) {
            Column(
                modifier = extrasModifier.fillMaxWidth(0.9f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                attachments()
            }
        }
        if (embeds != null) {
            Column(
                modifier = extrasModifier.fillMaxWidth(0.9f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                embeds()
            }
        }
        if (components != null) {
            Column(modifier = extrasModifier.fillMaxWidth(0.95f)) {
                components()
            }
        }
        if (reactions != null) {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = extrasModifier,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                reactions()
            }
        }
    }
}

private val CompactExtrasIndent = 16.dp

private val MentionHighlight = Color(0xFFF0B232)
