package tools.senko.opencord.ui.components.attachment

import tools.senko.opencord.rest.service.DiscordCdnServiceImpl
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import tools.senko.opencord.R
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.util.chatDisplay

/**
 * A video in a message: its first frame with a play button. The player is only created in the
 * media viewer, since a player per video in the list makes scrolling slow.
 */
@Composable
fun AttachmentVideoPreview(
    proxyUrl: String,
    /** The video's size, so the frame is asked for no bigger than it's shown */
    width: Int,
    height: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Usually the message's long-press, which the click handler would otherwise swallow */
    onLongClick: (() -> Unit)? = null,
    /** Discord flagged it as explicit and the filter applies here: blurred until tapped */
    explicit: Boolean = false,
) {
    val maxSide = chatDisplay.previewMaxSide
    val explicitState = rememberExplicitState(explicit, proxyUrl)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        OCImage(
            // Discord's media proxy returns a frame of the video as an image
            url = DiscordCdnServiceImpl.getMediaPreviewUrl(proxyUrl, width, height, maxSide) + "&format=webp",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .explicitBlur(explicitState.hidden),
        )
        if (explicitState.hidden) {
            ExplicitOverlay(onReveal = explicitState.reveal)
            return@Box
        }
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.6f),
            contentColor = Color.White,
            modifier = Modifier.size(56.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_play),
                contentDescription = "Play video",
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}
