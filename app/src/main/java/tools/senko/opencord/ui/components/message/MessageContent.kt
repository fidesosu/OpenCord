package tools.senko.opencord.ui.components.message

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import tools.senko.opencord.ast.node.SPOILER_TAG
import tools.senko.opencord.ui.util.messageInlineContent

@Composable
fun MessageContent(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    /** Put in front of the text, e.g. the compact layout's time and name */
    prefix: AnnotatedString? = null,
    /** Put after the text, e.g. the compact layout's edited mark */
    suffix: AnnotatedString? = null,
) {
    // Spoilers stay covered until tapped; tapping one reveals all of them in the message
    var revealed by remember(text) { mutableStateOf(false) }
    val cover = MaterialTheme.colorScheme.onSurfaceVariant
    val shown = remember(text, revealed, cover, prefix, suffix) {
        val body = if (revealed) text else text.coverSpoilers(cover) { revealed = true }
        if (prefix == null && suffix == null) {
            body
        } else {
            AnnotatedString.Builder().apply {
                if (prefix != null) append(prefix)
                append(body)
                if (suffix != null) append(suffix)
            }.toAnnotatedString()
        }
    }

    Text(
        modifier = modifier,
        text = shown,
        inlineContent = messageInlineContent(),
    )
}

private fun AnnotatedString.coverSpoilers(cover: Color, onReveal: () -> Unit): AnnotatedString {
    val spoilers = getStringAnnotations(SPOILER_TAG, 0, length)
    if (spoilers.isEmpty()) return this
    val hidden = SpanStyle(color = cover, background = cover)
    return AnnotatedString.Builder(this).apply {
        for (spoiler in spoilers) {
            addStyle(hidden, spoiler.start, spoiler.end)
            addLink(
                LinkAnnotation.Clickable(
                    tag = SPOILER_TAG,
                    styles = TextLinkStyles(style = hidden),
                    linkInteractionListener = { onReveal() },
                ),
                spoiler.start,
                spoiler.end,
            )
        }
    }.toAnnotatedString()
}
