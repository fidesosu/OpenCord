package tools.senko.opencord.ui.components.attachment

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.screens.media.sharedMedia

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
    /** The original URL, when tapping opens the media viewer: the picture then flies into it */
    viewerUrl: String? = null,
    onClick: (() -> Unit)? = null,
    /** Usually the message's long-press, which a click handler here would otherwise swallow */
    onLongClick: (() -> Unit)? = null,
) {
    val safeWidth = width.coerceAtLeast(1)
    val safeHeight = height.coerceAtLeast(1)
    // Pixels as dp, but small images still get a usable size
    val maxWidth = with(LocalDensity.current) { safeWidth.toDp() * density / 2f }.coerceAtLeast(160.dp)

    // Decoded no bigger than the media proxy sends it (see DiscordCdnServiceImpl.previewSize)
    val (decodeWidth, decodeHeight) = DiscordCdnServiceImpl.previewSize(safeWidth, safeHeight)

    OCImage(
        url = url,
        size = OCSize(decodeWidth, decodeHeight),
        contentScale = ContentScale.Crop,
        // The viewer shows this while the original loads
        memoryCacheKey = url,
        modifier = modifier
            .sharedMedia(viewerUrl)
            .widthIn(max = maxWidth)
            .aspectRatio(safeWidth.toFloat() / safeHeight, matchHeightConstraintsFirst = true)
            .clip(MaterialTheme.shapes.small)
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick)
                } else {
                    Modifier
                },
            ),
    )
}
