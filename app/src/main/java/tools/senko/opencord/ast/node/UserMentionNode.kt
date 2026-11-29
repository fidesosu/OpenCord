package tools.senko.opencord.ast.node

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import tools.senko.opencord.ui.theme.Blurple
import tools.senko.simpleast.Node

class UserMentionNode<RC>(
    private val userId: String?
) : Node<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        withStyle(
            SpanStyle(
                color = Blurple,
                background = Blurple.copy(alpha = 0.2f),
                fontWeight = FontWeight.SemiBold,
            ),
        ) {
            append("@$userId")
        }
    }
}
