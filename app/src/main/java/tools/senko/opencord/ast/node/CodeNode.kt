package tools.senko.opencord.ast.node

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import tools.senko.simpleast.Node

private val CodeBackground = Color(0x40808080)

/** `inline code` or a ```code block```, shown as is in a monospace font */
class CodeNode<RC>(
    private val content: String,
    private val block: Boolean,
) : Node<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        // A block always starts on its own line and ends one
        if (block && length > 0 && !toString().endsWith('\n')) append('\n')
        withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = CodeBackground)) {
            append(if (block) content.trimEnd('\n') else content)
        }
        if (block) append('\n')
    }
}
