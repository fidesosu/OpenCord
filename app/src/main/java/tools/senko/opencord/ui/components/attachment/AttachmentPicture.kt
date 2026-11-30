package tools.senko.opencord.ui.components.attachment

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize

/**
 * A picture in a message, laid out at its aspect ratio before it has loaded (so the list doesn't
 * jump while scrolling) and never wider than its own size.
 */
@Composable
fun AttachmentPicture(
    url: String,
    width: Int,
    height: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val safeWidth = width.coerceAtLeast(1)
    val safeHeight = height.coerceAtLeast(1)
    // Pixels as dp, but small images still get a usable size
    val maxWidth = with(LocalDensity.current) { safeWidth.toDp() * density / 2f }.coerceAtLeast(160.dp)

    OCImage(
        url = url,
        size = OCSize(safeWidth, safeHeight),
        contentScale = ContentScale.Crop,
        modifier = modifier
            .widthIn(max = maxWidth)
            .aspectRatio(safeWidth.toFloat() / safeHeight, matchHeightConstraintsFirst = true)
            .clip(MaterialTheme.shapes.small)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    )
}
