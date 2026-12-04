package tools.senko.opencord.ui.screens.home.panels.messagemenu

import tools.senko.opencord.domain.message.DomainMessageMemberJoin
import tools.senko.opencord.domain.message.DomainMessageSystem
import tools.senko.opencord.ui.screens.home.panels.chat.ChatSystemMessage
import tools.senko.opencord.ui.screens.home.panels.chat.systemMessageIcon
import tools.senko.opencord.ui.screens.home.panels.chat.systemMessageText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import tools.senko.opencord.R
import tools.senko.opencord.domain.message.DomainMessage
import tools.senko.opencord.domain.message.DomainMessageRegular
import tools.senko.opencord.ui.components.message.MessageAuthor
import tools.senko.opencord.ui.components.message.MessageAvatar
import tools.senko.opencord.ui.components.message.MessageContent
import tools.senko.opencord.ui.components.message.MessageRegular
import tools.senko.opencord.ui.components.message.reply.MessageReferenced
import tools.senko.opencord.ui.components.message.reply.MessageReferencedAuthor
import tools.senko.opencord.ui.components.message.reply.MessageReferencedContent
import tools.senko.opencord.ui.util.ContentAlpha
import tools.senko.opencord.ui.util.ProvideContentAlpha
import tools.senko.opencord.ui.util.ifComposable

@Composable
fun MessageMenuPreviewMessage(
    message: DomainMessage,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    when (message) {
        is DomainMessageRegular -> {
            MessageRegular(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(
                        enabled = onClick != null,
                        onClick = onClick ?: {},
                    ),
                mentioned = false,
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
                    if (message.contentRendered.isNotEmpty()) {
                        MessageContent(
                            text = message.contentRendered,
                        )
                    } else {
                        ProvideContentAlpha(ContentAlpha.high) {
                            ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic)) {
                                if (message.attachments.isNotEmpty()) {
                                    Text(pluralStringResource(R.plurals.message_attachments, message.attachments.size, message.attachments.size))
                                } else if (message.embeds.isNotEmpty()) {
                                    Text(pluralStringResource(R.plurals.message_embeds, message.embeds.size, message.embeds.size))
                                }
                            }
                        }
                    }
                },
            )
        }
        is DomainMessageMemberJoin -> ChatSystemMessage(
            text = stringResource(R.string.chat_member_joined, message.author.displayName),
            timestamp = message.formattedTimestamp,
            modifier = modifier,
        )
        is DomainMessageSystem -> ChatSystemMessage(
            text = systemMessageText(message),
            timestamp = message.formattedTimestamp,
            icon = systemMessageIcon(message),
            modifier = modifier,
        )
        else -> {}
    }
}
