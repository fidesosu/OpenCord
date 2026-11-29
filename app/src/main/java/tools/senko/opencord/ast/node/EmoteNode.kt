package tools.senko.opencord.ast.node

import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.AnnotatedString
import tools.senko.simpleast.Node

class EmoteNode<RC>(
    val emoteId: String
) : Node<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        appendInlineContent("emote", emoteId)
    }
}
