package tools.senko.opencord.ast.node

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import tools.senko.simpleast.Node

class SpoilerNode<RC> : Node.Parent<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        withStyle(
            SpanStyle(
                background = Color.Black,
            ),
        ) {
            super.render(builder, renderContext)
        }
    }
}
