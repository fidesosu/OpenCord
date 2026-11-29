package tools.senko.opencord.ast.node

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import tools.senko.simpleast.Node

class StyledNode<RC>(
    val styles: Collection<SpanStyle>,
) : Node.Parent<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        var style = SpanStyle()

        styles.forEach {
            style += it
        }

        withStyle(style) {
            super.render(builder, renderContext)
        }
    }
}
