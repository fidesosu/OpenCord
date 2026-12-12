package tools.senko.opencord.ui.components.embed

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import tools.senko.opencord.rest.models.embed.ApiEmbedMedia
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.attachment.AttachmentVideo
import tools.senko.opencord.ui.components.attachment.ExplicitOverlay
import tools.senko.opencord.ui.components.attachment.GifBadge
import tools.senko.opencord.ui.components.attachment.explicitBlur
import tools.senko.opencord.ui.components.attachment.rememberExplicitState
import tools.senko.opencord.ui.util.chatDisplay

/**
 * A GIF that Discord turned into a video (Tenor, Giphy...): plays silently on a loop, or, when
 * GIFs don't play by themselves, shows its still frame with a badge until tapped
 */
@Composable
fun EmbedGifv(
    video: ApiEmbedMedia,
    thumbnail: ApiEmbedMedia?,
    modifier: Modifier = Modifier,
    explicit: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val display = chatDisplay
    var playing by remember(video.url) { mutableStateOf(false) }
    val explicitState = rememberExplicitState(explicit, video.url)
    val still = (!display.autoplayGifs && !playing) || explicitState.hidden

    Box(
        modifier = modifier
            .heightIn(max = 400.dp)
            .aspectRatio(ratio = video.aspectRatio, matchHeightConstraintsFirst = true)
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(
                onClick = { playing = true },
                onLongClick = onLongClick,
            ),
    ) {
        if (!still && video.proxyUrl != null) {
            AttachmentVideo(
                url = video.proxyUrl,
                loopAsGif = true,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            if (thumbnail != null) {
                OCImage(
                    url = thumbnail.previewUrl(display.previewMaxSide),
                    contentScale = ContentScale.Crop,
                    animate = false,
                    modifier = Modifier
                        .matchParentSize()
                        .explicitBlur(explicitState.hidden),
                )
            }
            if (explicitState.hidden) ExplicitOverlay(onReveal = explicitState.reveal) else GifBadge()
        }
    }
}
