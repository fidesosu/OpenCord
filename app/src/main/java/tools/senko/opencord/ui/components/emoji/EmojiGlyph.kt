package tools.senko.opencord.ui.components.emoji

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import tools.senko.opencord.R
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize

/** An emoji at [size]: a server emoji's image, or a unicode one as text of the same size */
@Composable
fun EmojiGlyph(
    emoji: DomainEmoji,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    when (emoji) {
        is DomainGuildEmoji -> OCImage(
            url = emoji.url,
            size = OCSize(64, 64),
            modifier = modifier.size(size),
        )
        is DomainUnicodeEmoji -> Text(
            text = emoji.emoji,
            // Unicode emoji draw a little smaller than their font size
            fontSize = with(LocalDensity.current) { (size * 0.9f).toSp() },
            modifier = modifier,
        )
        else -> {}
    }
}

/**
 * Where an emoji would go when there is none: a dashed ring with a faint add-emoji mark, so it
 * reads as an empty slot rather than as a chosen emoji
 */
@Composable
fun EmptyEmojiSlot(
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val color = MaterialTheme.colorScheme.outline
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .drawBehind {
                val stroke = 1.5.dp.toPx()
                drawCircle(
                    color = color,
                    radius = (this.size.minDimension - stroke) / 2,
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx())),
                    ),
                )
            },
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_add_reaction),
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(size * 0.6f),
        )
    }
}
