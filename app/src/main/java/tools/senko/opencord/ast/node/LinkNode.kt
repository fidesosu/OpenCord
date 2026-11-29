package tools.senko.opencord.ast.node

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import tools.senko.simpleast.Node

private val LinkColor = Color(0xFF4FA3FF)

/** A link that opens [url] when tapped; its children are the visible text */
class LinkNode<RC>(
    private val url: String,
) : Node.Parent<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        val link = LinkAnnotation.Url(
            url = url,
            styles = TextLinkStyles(
                style = SpanStyle(color = LinkColor),
                pressedStyle = SpanStyle(color = LinkColor, textDecoration = TextDecoration.Underline),
            ),
        )
        withLink(link) {
            super.render(builder, renderContext)
        }
    }
}
