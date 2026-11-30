package tools.senko.opencord.ast.node

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import tools.senko.opencord.ui.theme.Blurple
import tools.senko.opencord.util.MentionNames
import tools.senko.opencord.util.Timestamp
import tools.senko.simpleast.Node

internal val MentionStyle = SpanStyle(
    color = Blurple,
    background = Blurple.copy(alpha = 0.2f),
    fontWeight = FontWeight.SemiBold,
)

/** `<@&id>`: shown in the role's color, like the official client */
class RoleMentionNode<RC>(private val roleId: Long) : Node<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        val role = MentionNames.role(roleId)
        val style = if (role != null && role.color != 0) {
            val color = Color(0xFF000000 or role.color.toLong())
            SpanStyle(color = color, background = color.copy(alpha = 0.15f), fontWeight = FontWeight.SemiBold)
        } else MentionStyle
        withStyle(style) {
            append("@${role?.name ?: "unknown-role"}")
        }
    }
}

/** `</name:id>`: a slash command, shown as `/name` */
class SlashCommandNode<RC>(private val name: String) : Node<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        withStyle(MentionStyle) { append("/$name") }
    }
}

/** `<t:unix:style>`: a time shown in the reader's own time zone and language */
class TimestampNode<RC>(
    private val epochSeconds: Long,
    private val style: Char?,
) : Node<RC>() {
    override fun render(builder: AnnotatedString.Builder, renderContext: RC): Unit = with(builder) {
        withStyle(SpanStyle(background = Color(0x30808080))) {
            append(Timestamp.formatMarkdownTimestamp(epochSeconds, style))
        }
    }
}
