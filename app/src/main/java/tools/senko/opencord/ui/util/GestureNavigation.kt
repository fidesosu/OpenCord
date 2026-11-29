package tools.senko.opencord.ui.util

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

@Composable
fun rememberGestureNavEnabled(): Boolean {
    val context = LocalContext.current

    @SuppressLint("DiscouragedApi")
    val navBarModeId = remember {
        context.resources.getIdentifier("config_navBarInteractionMode", "integer", "android")
    }

    return remember(context) {
        val navBarMode = if (navBarModeId <= 0) null else {
            context.resources.getInteger(navBarModeId)
        }

        // If mode is gesture nav
        navBarMode == 2
    }
}

/**
 * Accounts for the system's navigation mode,
 * if gestures are enabled then no bottom padding is applied,
 * otherwise for any other mode the full PaddingValues are used.
 */
fun Modifier.paddingOrGestureNav(paddingValues: PaddingValues): Modifier = composed {
    val isGestureNavEnabled = rememberGestureNavEnabled()

    if (isGestureNavEnabled) {
        padding(VoidablePaddingValues(paddingValues, bottom = false))
    } else {
        padding(paddingValues)
    }
}

/**
 * Controls the appearance of the system bars. The activities draw edge-to-edge
 * (see [androidx.activity.enableEdgeToEdge]), so the bars are transparent and
 * only the color of their icons can be chosen.
 */
@Composable
fun SystemBarsControl(
    isLight: Boolean = MaterialTheme.colorScheme.surface.luminance() > 0.5f,
) {
    val view = LocalView.current

    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = isLight
            isAppearanceLightNavigationBars = isLight
        }
    }
}
