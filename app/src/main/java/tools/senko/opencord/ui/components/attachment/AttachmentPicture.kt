package tools.senko.opencord.ui.components.attachment

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import tools.senko.opencord.ui.util.chatDisplay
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
    /** A GIF (or other animation): shown still, with a badge, when GIFs don't play by themselves */
    isGif: Boolean = false,
    /** Discord flagged it as explicit and the filter applies here: blurred until tapped */
    explicit: Boolean = false,
) {
    val display = chatDisplay
    val safeWidth = width.coerceAtLeast(1)
    val safeHeight = height.coerceAtLeast(1)
    // Pixels as dp, but small images still get a usable size
    val maxWidth = with(LocalDensity.current) { safeWidth.toDp() * density / 2f }.coerceAtLeast(160.dp)

    // Decoded no bigger than the media proxy sends it (see DiscordCdnServiceImpl.previewSize)
    val (decodeWidth, decodeHeight) = DiscordCdnServiceImpl.previewSize(safeWidth, safeHeight, display.previewMaxSide)

    var playing by remember(url) { mutableStateOf(false) }
    val still = isGif && !display.autoplayGifs && !playing
    val explicitState = rememberExplicitState(explicit, url)

    Box(
        modifier = modifier
            .sharedMedia(viewerUrl)
            .widthIn(max = maxWidth)
            .aspectRatio(safeWidth.toFloat() / safeHeight, matchHeightConstraintsFirst = true)
            .clip(MaterialTheme.shapes.small)
            .then(
                if (onClick != null || onLongClick != null || still) {
                    Modifier.combinedClickable(
                        // The first tap on a still GIF starts it; after that, taps open the viewer
                        onClick = { if (still) playing = true else onClick?.invoke() },
                        onLongClick = onLongClick,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        OCImage(
            url = url,
            size = OCSize(decodeWidth, decodeHeight),
            contentScale = ContentScale.Crop,
            // The viewer shows this while the original loads
            memoryCacheKey = url,
            animate = !still,
            modifier = Modifier
                .matchParentSize()
                .explicitBlur(explicitState.hidden),
        )
        if (still && !explicitState.hidden) GifBadge()
        if (explicitState.hidden) ExplicitOverlay(onReveal = explicitState.reveal)
    }
}

/** Whether a picture is (probably) a GIF, going by its content type or URL */
fun isGifUrl(url: String?, contentType: String? = null): Boolean =
    contentType == "image/gif" ||
        url?.substringBefore('?')?.endsWith(".gif", ignoreCase = true) == true
