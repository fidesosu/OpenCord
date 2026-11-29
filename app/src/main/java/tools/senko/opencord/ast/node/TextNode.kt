package tools.senko.opencord.ast.node

import androidx.compose.ui.text.AnnotatedString
import tools.senko.simpleast.Node

open class TextNode<RC>(
    val content: String,
) : Node<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        append(content)
    }
}
