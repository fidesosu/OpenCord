package tools.senko.opencord.ast.node

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import tools.senko.simpleast.Node

/** The builder's last character (it has no direct way to read its text) */
internal fun AnnotatedString.Builder.lastChar(): Char? =
    if (length == 0) null else toAnnotatedString().text.last()

private val MutedColor = Color(0xFF8E9297)

/** Block nodes start on their own line; the newline after them is left to the text that follows */
private fun AnnotatedString.Builder.startLine() {
    if (length > 0 && lastChar() != '\n') append('\n')
}

/** `# Heading`, `## Heading`, `### Heading` */
class HeadingNode<RC>(private val level: Int) : Node.Parent<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        startLine()
        val size = when (level) {
            1 -> 1.5.em
            2 -> 1.3.em
            else -> 1.15.em
        }
        withStyle(SpanStyle(fontSize = size, fontWeight = FontWeight.Bold)) {
            super.render(builder, renderContext)
        }
    }
}

/** `-# small text` */
class SubtextNode<RC> : Node.Parent<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        startLine()
        withStyle(SpanStyle(fontSize = 0.8.em, color = MutedColor)) {
            super.render(builder, renderContext)
        }
    }
}

/** `> quote` (one line) or `>>> quote` (the rest of the message) */
class QuoteNode<RC> : Node.Parent<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        startLine()
        withStyle(SpanStyle(color = MutedColor, fontWeight = FontWeight.Bold)) { append("▎ ") }
        super.render(builder, renderContext)
    }
}

/** `- item`, `* item` or `1. item`, indented by the leading spaces */
class ListItemNode<RC>(
    private val bullet: String,
    private val depth: Int,
) : Node.Parent<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        startLine()
        append("    ".repeat(depth))
        append(if (bullet.endsWith('.')) "$bullet " else if (depth == 0) "•  " else "◦  ")
        super.render(builder, renderContext)
    }
}
