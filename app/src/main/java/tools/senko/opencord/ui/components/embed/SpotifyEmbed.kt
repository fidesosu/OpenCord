package tools.senko.opencord.ui.components.embed

import android.annotation.SuppressLint
import android.webkit.WebSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.accompanist.web.WebView
import com.google.accompanist.web.rememberWebViewState
import tools.senko.opencord.R
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.util.ScrollableWebView

private val SpotifyGreen = Color(0xFF1DB954)

/**
 * A Spotify link as a card: the cover, title and artist. The player (a web page) only loads
 * once play is tapped; a web view per link made scrolling past them slow, and each one
 * downloaded the whole player again every time it scrolled back into view.
 */
@Composable
fun SpotifyEmbed(
    embedUrl: String,
    isSpotifyTrack: Boolean,
    title: String?,
    description: String?,
    coverUrl: String?,
) {
    var playing by rememberSaveable(embedUrl) { mutableStateOf(false) }

    if (playing) {
        SpotifyPlayer(embedUrl = embedUrl, isSpotifyTrack = isSpotifyTrack)
        return
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                if (coverUrl != null) {
                    OCImage(
                        url = coverUrl,
                        size = OCSize(192, 192),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(SpotifyGreen))
                    Text(
                        text = "Spotify",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (description != null) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            FilledTonalIconButton(onClick = { playing = true }) {
                Icon(
                    painter = painterResource(R.drawable.ic_play),
                    contentDescription = null,
                )
            }
        }
    }
}

@Composable
private fun SpotifyPlayer(
    embedUrl: String,
    isSpotifyTrack: Boolean,
) {
    WebView(
        state = rememberWebViewState(embedUrl),
        captureBackPresses = false,
        onCreated = { webView ->
            webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            webView.settings.apply {
                @SuppressLint("SetJavaScriptEnabled")
                javaScriptEnabled = true
                allowFileAccess = false
                mediaPlaybackRequiresUserGesture = false
                cacheMode = WebSettings.LOAD_DEFAULT
                setGeolocationEnabled(false)
            }
        },
        factory = { ScrollableWebView(it) },
        modifier = Modifier
            .height(if (isSpotifyTrack) 80.dp else 380.dp),
    )
}
