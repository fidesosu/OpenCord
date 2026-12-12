package tools.senko.opencord.ui.components.message

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import tools.senko.opencord.R
import androidx.compose.ui.res.stringResource

/**
 * The start of a message in compact mode: "12:34 Name " in front of its text, so the text
 * wraps under the name instead of beside an avatar. Tapping the name calls [onAuthorClick].
 */
@Composable
fun rememberCompactHeader(
    time: String,
    author: String,
    isBot: Boolean,
    onAuthorClick: () -> Unit,
): AnnotatedString {
    val timeColor = MaterialTheme.colorScheme.onSurfaceVariant
    val nameColor = MaterialTheme.colorScheme.onSurface
    val botColor = MaterialTheme.colorScheme.primary
    val botLabel = stringResource(R.string.chat_bot_label)
    val onClick by rememberUpdatedState(onAuthorClick)

    return remember(time, author, isBot, timeColor, nameColor, botColor, botLabel) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = timeColor, fontSize = 11.sp)) {
                append(time)
            }
            append(' ')
            withLink(
                LinkAnnotation.Clickable(
                    tag = COMPACT_AUTHOR_TAG,
                    styles = TextLinkStyles(SpanStyle(color = nameColor, fontWeight = FontWeight.SemiBold)),
                    linkInteractionListener = { onClick() },
                ),
            ) {
                append(author)
            }
            if (isBot) {
                append(' ')
                withStyle(SpanStyle(color = botColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)) {
                    append(botLabel)
                }
            }
            append("  ")
        }
    }
}

/** " (edited)" after a compact message's text, in place of the pencil the normal layout shows */
@Composable
fun rememberCompactEditedMark(): AnnotatedString {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val label = stringResource(R.string.display_compact_edited)
    return remember(color, label) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = color, fontSize = 10.sp)) {
                append(' ')
                append(label)
            }
        }
    }
}

private const val COMPACT_AUTHOR_TAG = "compact_author"
