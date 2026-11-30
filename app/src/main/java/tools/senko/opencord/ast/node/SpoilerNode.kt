package tools.senko.opencord.ast.node

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import tools.senko.simpleast.Node

/** `||hidden||`: marked with a [SPOILER_TAG] annotation, hidden by MessageContent until tapped */
class SpoilerNode<RC> : Node.Parent<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        pushStringAnnotation(SPOILER_TAG, "")
        super.render(builder, renderContext)
        pop()
    }
}

const val SPOILER_TAG = "spoiler"
