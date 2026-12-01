package tools.senko.opencord.ui.components.message

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tools.senko.opencord.R
import tools.senko.opencord.domain.attachment.DomainPictureAttachment
import tools.senko.opencord.domain.message.DomainForward
import tools.senko.opencord.domain.message.DomainPoll
import tools.senko.opencord.domain.message.DomainSticker
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.components.attachment.AttachmentPicture

/** A forwarded message, under a "Forwarded" label with a bar like a quote */
@Composable
fun MessageForward(
    forward: DomainForward,
    text: AnnotatedString?,
    modifier: Modifier = Modifier,
) {
    val bar = MaterialTheme.colorScheme.outlineVariant
    Row(modifier = modifier.height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .width(4.dp)
                .fillMaxHeight()
                .clip(MaterialTheme.shapes.extraSmall)
                .background(bar),
        )
        Column(
            modifier = Modifier.padding(start = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.message_forwarded),
                style = MaterialTheme.typography.labelMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (text != null && text.isNotEmpty()) MessageContent(text = text)
            for (attachment in forward.attachments.filterIsInstance<DomainPictureAttachment>()) {
                AttachmentPicture(
                    url = attachment.previewUrl,
                    width = attachment.width,
                    height = attachment.height,
                    modifier = Modifier.heightIn(max = 300.dp),
                )
            }
        }
    }
}

@Composable
fun MessageStickers(stickers: List<DomainSticker>, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (sticker in stickers) {
            if (sticker.isLottie) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(120.dp),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                        Text(sticker.name, style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else {
                OCImage(
                    url = sticker.url,
                    size = OCSize(160, 160),
                    modifier = Modifier.size(140.dp),
                )
            }
        }
    }
}

/** A poll: its answers with how many voted for each; tapping one votes for it */
@Composable
fun MessagePoll(
    poll: DomainPoll,
    onVote: (answerId: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = poll.totalVotes
    val showResults = poll.meVoted || poll.ended
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.widthIn(max = 420.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(poll.question, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            for (answer in poll.answers) {
                val fraction = if (total == 0) 0f else answer.votes.toFloat() / total
                val border = if (answer.meVoted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .border(1.dp, border, MaterialTheme.shapes.medium)
                        .clickable(enabled = !poll.ended) { onVote(answer.id) },
                ) {
                    if (showResults) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .fillMaxWidth(fraction)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = listOfNotNull(answer.emoji, answer.text).joinToString(" "),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (showResults) {
                            Text(
                                text = "${(fraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
            Text(
                text = buildString {
                    append(pluralStringResource(R.plurals.poll_votes, total, total))
                    if (poll.ended) append(" • ").append(stringResource(R.string.poll_ended))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
