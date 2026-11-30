package tools.senko.opencord.ast.node

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import tools.senko.opencord.ui.theme.Blurple
import tools.senko.simpleast.Node
import tools.senko.opencord.util.MentionNames
import tools.senko.opencord.util.MessageRenderContext

/** `<@id>`, or @everyone / @here ([everyone]) */
class UserMentionNode<RC>(
    private val userId: String?,
    private val everyone: String? = null,
) : Node<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        val text = when {
            everyone != null -> "@$everyone"
            else -> {
                val id = userId?.toLongOrNull()
                val name = id?.let { (renderContext as? MessageRenderContext)?.users?.get(it) ?: MentionNames.user(it) }
                "@" + (name ?: "unknown-user")
            }
        }
        withStyle(
            SpanStyle(
                color = Blurple,
                background = Blurple.copy(alpha = 0.2f),
                fontWeight = FontWeight.SemiBold,
            ),
        ) {
            append(text)
        }
    }
}
