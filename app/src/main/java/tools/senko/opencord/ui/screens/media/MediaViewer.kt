package tools.senko.opencord.ui.screens.media

import android.content.Intent
import android.os.Parcelable
import android.widget.FrameLayout
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize
import org.koin.compose.koinInject
import tools.senko.opencord.R
import tools.senko.opencord.manager.DownloadManager
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.min

@Parcelize
@Immutable
data class ViewerMedia(
    val url: String,
    val isVideo: Boolean,
    val width: Int,
    val height: Int,
    val filename: String?,
    /** The smaller version shown in chat; shown from memory while [url] loads */
    val previewUrl: String? = null,
) : Parcelable

@Parcelize
@Immutable
data class MediaViewerData(
    val media: List<ViewerMedia>,
    val startIndex: Int,
) : Parcelable

/**
 * Opens the media viewer. Provided by the activity, so anything showing media (messages,
 * embeds, later plugins) can open it without passing callbacks through every screen.
 */
val LocalMediaViewer = staticCompositionLocalOf<(MediaViewerData) -> Unit> { {} }

private const val MAX_SCALE = 5f

/** How far the media has to be dragged to close the viewer when let go */
private val DISMISS_DISTANCE = 120.dp

/** How long a swiped-away picture takes to leave the screen */
private const val DISMISS_OUT_MS = 180

/** A fling faster than this (px/s) closes it, however short */
private const val DISMISS_VELOCITY = 2500f

@Composable
fun MediaViewerScreen(
    data: MediaViewerData,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val downloads: DownloadManager = koinInject()
    val toasts: ToastManager = koinInject()
    val scope = rememberCoroutineScope()

    val pagerState = rememberPagerState(initialPage = data.startIndex) { data.media.size }
    var zoomed by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    val current = data.media[pagerState.currentPage]

    // Swipe down (or up) to close: the media follows the finger and the background fades
    // A plain float updated right in the drag callback: launching a snapTo per delta left some
    // queued past the release, where they cancelled the spring back and the picture stayed down
    var dismissOffset by remember { mutableFloatStateOf(0f) }
    // The spring back or fling out after a drag; a new drag takes over from where it is
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val dismissDistance = with(LocalDensity.current) { DISMISS_DISTANCE.toPx() }
    val dragProgress = (abs(dismissOffset) / (dismissDistance * 2)).coerceIn(0f, 1f)
    // Swiped away: the picture leaves the screen instead of flying back into its thumbnail
    var swipedAway by remember { mutableStateOf(false) }
    val screenHeight = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
    val dismissDrag = rememberDraggableState { delta ->
        if (!swipedAway) dismissOffset += delta
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 1f - dragProgress))
            .draggable(
                state = dismissDrag,
                orientation = Orientation.Vertical,
                enabled = !zoomed && !swipedAway,
                onDragStarted = { settleJob?.cancel() },
                onDragStopped = { velocity ->
                    settleJob?.cancel()
                    settleJob = scope.launch {
                        if (abs(dismissOffset) > dismissDistance || abs(velocity) > DISMISS_VELOCITY) {
                            swipedAway = true
                            val direction = if (dismissOffset + velocity * 0.1f < 0f) -1f else 1f
                            animate(dismissOffset, direction * screenHeight, animationSpec = tween(DISMISS_OUT_MS)) { value, _ ->
                                dismissOffset = value
                            }
                            onBackClick()
                        } else {
                            animate(dismissOffset, 0f, initialVelocity = velocity) { value, _ ->
                                dismissOffset = value
                            }
                        }
                    }
                },
            ),
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !zoomed,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                // A layout offset, not a graphics layer: the shared element on close starts from
                // the laid-out position, so it flies from where the finger left the picture
                .offset { IntOffset(0, dismissOffset.roundToInt()) },
        ) { page ->
            val media = data.media[page]
            if (media.isVideo) {
                VideoPage(
                    url = media.url,
                    active = page == pagerState.currentPage,
                )
            } else {
                ZoomableImagePage(
                    media = media,
                    // Only the page on screen flies back into its thumbnail; the ones next to
                    // it would cross the screen to theirs
                    shared = page == pagerState.currentPage && !swipedAway,
                    onZoomChange = { if (page == pagerState.currentPage) zoomed = it },
                    onTap = { showControls = !showControls },
                )
            }
        }

        if (showControls && dismissOffset == 0f) {
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                contentColor = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.media_close))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = current.filename ?: current.url.substringAfterLast('/').substringBefore('?'),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (data.media.size > 1) {
                            Text(
                                text = "${pagerState.currentPage + 1} / ${data.media.size}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                toasts.showToast(R.string.media_downloading)
                                try {
                                    downloads.downloadToDownloads(current.url.toUri(), current.filename)
                                    toasts.showToast(R.string.media_saved)
                                } catch (e: Exception) {
                                    toasts.showToast(R.string.media_download_failed)
                                }
                            }
                        },
                    ) {
                        Icon(painterResource(R.drawable.ic_download), contentDescription = stringResource(R.string.media_download))
                    }
                    IconButton(
                        onClick = {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, current.url.toUri())
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        },
                    ) {
                        Icon(painterResource(R.drawable.ic_link), contentDescription = stringResource(R.string.media_open_browser))
                    }
                    IconButton(
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, current.url)
                            context.startActivity(
                                Intent.createChooser(share, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        },
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.media_share))
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableImagePage(
    media: ViewerMedia,
    shared: Boolean,
    onZoomChange: (Boolean) -> Unit,
    onTap: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    fun update(newScale: Float, newOffset: Offset) {
        scale = newScale.coerceIn(1f, MAX_SCALE)
        offset = if (scale == 1f) Offset.Zero else newOffset
        onZoomChange(scale > 1f)
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        update(scale * zoomChange, offset + panChange * scale)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { if (scale > 1f) update(1f, Offset.Zero) else update(2.5f, Offset.Zero) },
                )
            }
            // Panning only while zoomed, so swipes go to the pager otherwise
            .transformable(state = transformState, canPan = { scale > 1f }),
    ) {
        // Laid out at the picture's own shape, so it grows out of the thumbnail without
        // changing shape (embeds can come without a size; those fill the screen)
        val ratio = if (media.width > 0 && media.height > 0) media.width.toFloat() / media.height else null
        OCImage(
            url = media.url,
            // Decode at the real resolution (capped), so zooming in stays sharp
            size = OCSize(min(media.width, 4096).coerceAtLeast(1), min(media.height, 4096).coerceAtLeast(1)),
            contentScale = ContentScale.Fit,
            // The thumbnail from the chat, already in memory, until the original has loaded
            placeholderMemoryCacheKey = media.previewUrl,
            modifier = Modifier
                .sharedMedia(media.url.takeIf { shared })
                .then(if (ratio != null) Modifier.aspectRatio(ratio) else Modifier.fillMaxSize())
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}

@Composable
private fun VideoPage(
    url: String,
    active: Boolean,
) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    // Only the page being looked at plays
    LaunchedEffect(active) {
        player.playWhenReady = active
    }

    AndroidView(
        factory = {
            PlayerView(it).apply {
                this.player = player
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                )
                setShowNextButton(false)
                setShowPreviousButton(false)
            }
        },
        modifier = Modifier.fillMaxSize(),
    )
}
