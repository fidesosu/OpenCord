package tools.senko.opencord.ui.components.attachment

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

/**
 * A video in a message: its first frame with a play button. The player is only created in the
 * media viewer, since a player per video in the list makes scrolling slow.
 */
@Composable
fun AttachmentVideoPreview(
    proxyUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Usually the message's long-press, which the click handler would otherwise swallow */
    onLongClick: (() -> Unit)? = null,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        OCImage(
            // Discord's media proxy returns a frame of the video as an image
            url = proxyUrl + (if ('?' in proxyUrl) "&" else "?") + "format=webp",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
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
