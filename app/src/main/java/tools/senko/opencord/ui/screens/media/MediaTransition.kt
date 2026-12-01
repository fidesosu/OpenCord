package tools.senko.opencord.ui.screens.media

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** The activity's shared transition layout, around its navigation host */
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The navigation transition of the screen this is in (the chat, or the media viewer) */
val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Lets a picture fly between the chat and the media viewer: the one opened grows out of its
 * thumbnail and shrinks back into it on close. [url] is the original URL, which both sides know
 * ([ViewerMedia.url]). Outside the navigation host (previews, sheets) this does nothing.
 */
@Composable
fun Modifier.sharedMedia(url: String?): Modifier {
    if (url == null) return this
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
    return with(shared) {
        this@sharedMedia.sharedElement(
            sharedContentState = rememberSharedContentState(key = "media:$url"),
            animatedVisibilityScope = visibility,
        )
    }
}
