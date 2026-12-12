package tools.senko.opencord.ui.components

import androidx.compose.material3.LocalAbsoluteTonalElevation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.DefaultAlpha
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import android.util.Log
import tools.senko.opencord.BuildConfig
import coil3.decode.BitmapFactoryDecoder
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size

/**
 * An image from a URL, through the app's shared image loader (see [tools.senko.opencord.OpenCord]),
 * which caches in memory and on disk.
 *
 * @param size the size to decode at; [OCSize.ORIGINAL] decodes at the size the image is laid out
 * at, never at full resolution.
 * @param memoryCacheKey keeps the decoded image under this key, so another screen can show it
 * through [placeholderMemoryCacheKey] while its own (bigger) version loads.
 * @param animate false shows an animated image (GIF, animated WebP) as its first frame.
 */
@Composable
fun OCImage(
    url: String?,
    modifier: Modifier = Modifier,
    size: OCSize = OCSize.ORIGINAL,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Fit,
    alpha: Float = DefaultAlpha,
    colorFilter: ColorFilter? = null,
    filterQuality: FilterQuality = DrawScope.DefaultFilterQuality,
    contentDescription: String? = null,
    memoryCacheKey: String? = null,
    placeholderMemoryCacheKey: String? = null,
    animate: Boolean = true,
) {
    val context = LocalContext.current

    val model = remember(url, size, memoryCacheKey, placeholderMemoryCacheKey, animate) {
        ImageRequest.Builder(context)
            .data(url)
            .apply {
                // Without a size, Coil uses the layout size
                if (size != OCSize.ORIGINAL) size.size?.let { size(it) }
            }
            .apply {
                if (animate) {
                    if (memoryCacheKey != null) memoryCacheKey(memoryCacheKey)
                } else {
                    // The plain bitmap decoder only reads the first frame. Kept apart in memory,
                    // so the moving version of the same URL isn't handed back instead
                    decoderFactory(BitmapFactoryDecoder.Factory())
                    memoryCacheKey("${memoryCacheKey ?: url}$STILL_KEY_SUFFIX")
                }
                if (placeholderMemoryCacheKey != null) placeholderMemoryCacheKey(placeholderMemoryCacheKey)
            }
            .crossfade(true)
            .build()
    }

    val placeholderColor = MaterialTheme.colorScheme.surfaceColorAtElevation(
        elevation = LocalAbsoluteTonalElevation.current + 2.dp,
    )
    val placeholder = remember(placeholderColor) { ColorPainter(placeholderColor) }

    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        placeholder = placeholder,
        // Keep the tonal block when loading fails, instead of a hole in the layout
        error = placeholder,
        // Failures only show as that block, so say what failed (debug builds)
        onError = if (BuildConfig.DEBUG) {
            { Log.w("OCImage", "Couldn't load $url", it.result.throwable) }
        } else null,
        modifier = modifier,
        alignment = alignment,
        contentScale = contentScale,
        alpha = alpha,
        colorFilter = colorFilter,
        filterQuality = filterQuality,
    )
}

private const val STILL_KEY_SUFFIX = "#still"

@JvmInline
@Immutable
value class OCSize(val size: Size?) {
    constructor(width: Int, height: Int)
            : this(Size(width, height))

    companion object {
        val ORIGINAL = OCSize(Size.ORIGINAL)
    }
}
