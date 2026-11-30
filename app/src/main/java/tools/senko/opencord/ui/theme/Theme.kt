package tools.senko.opencord.ui.theme

import tools.senko.opencord.manager.ThemeMode
import tools.senko.opencord.manager.AppearanceSettings
import tools.senko.opencord.manager.AppearanceManager
import org.koin.compose.koinInject
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Immutable
import androidx.compose.material3.Typography
import androidx.compose.material3.Shapes
import androidx.compose.material3.ColorScheme
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = ColorLightPrimary,
    onPrimary = ColorLightOnPrimary,
    primaryContainer = ColorLightPrimaryContainer,
    onPrimaryContainer = ColorLightOnPrimaryContainer,
    secondary = ColorLightSecondary,
    onSecondary = ColorLightOnSecondary,
    secondaryContainer = ColorLightSecondaryContainer,
    onSecondaryContainer = ColorLightOnSecondaryContainer,
    tertiary = ColorLightTertiary,
    onTertiary = ColorLightOnTertiary,
    tertiaryContainer = ColorLightTertiaryContainer,
    onTertiaryContainer = ColorLightOnTertiaryContainer,
    error = ColorLightError,
    errorContainer = ColorLightErrorContainer,
    onError = ColorLightOnError,
    onErrorContainer = ColorLightOnErrorContainer,
    background = ColorLightBackground,
    onBackground = ColorLightOnBackground,
    surface = ColorLightSurface,
    onSurface = ColorLightOnSurface,
    surfaceVariant = ColorLightSurfaceVariant,
    onSurfaceVariant = ColorLightOnSurfaceVariant,
    outline = ColorLightOutline,
    inverseOnSurface = ColorLightInverseOnSurface,
    inverseSurface = ColorLightInverseSurface,
    inversePrimary = ColorLightInversePrimary,
    surfaceTint = ColorLightSurfaceTint,
    outlineVariant = ColorLightOutlineVariant,
    scrim = ColorLightScrim,
)

private val DarkColors = darkColorScheme(
    primary = ColorDarkPrimary,
    onPrimary = ColorDarkOnPrimary,
    primaryContainer = ColorDarkPrimaryContainer,
    onPrimaryContainer = ColorDarkOnPrimaryContainer,
    secondary = ColorDarkSecondary,
    onSecondary = ColorDarkOnSecondary,
    secondaryContainer = ColorDarkSecondaryContainer,
    onSecondaryContainer = ColorDarkOnSecondaryContainer,
    tertiary = ColorDarkTertiary,
    onTertiary = ColorDarkOnTertiary,
    tertiaryContainer = ColorDarkTertiaryContainer,
    onTertiaryContainer = ColorDarkOnTertiaryContainer,
    error = ColorDarkError,
    errorContainer = ColorDarkErrorContainer,
    onError = ColorDarkOnError,
    onErrorContainer = ColorDarkOnErrorContainer,
    background = ColorDarkBackground,
    onBackground = ColorDarkOnBackground,
    surface = ColorDarkSurface,
    onSurface = ColorDarkOnSurface,
    surfaceVariant = ColorDarkSurfaceVariant,
    onSurfaceVariant = ColorDarkOnSurfaceVariant,
    outline = ColorDarkOutline,
    inverseOnSurface = ColorDarkInverseOnSurface,
    inverseSurface = ColorDarkInverseSurface,
    inversePrimary = ColorDarkInversePrimary,
    surfaceTint = ColorDarkSurfaceTint,
    outlineVariant = ColorDarkOutlineVariant,
    scrim = ColorDarkScrim,
)

/**
 * A complete look for the app. The built-in one is OpenCord's colors (or the wallpaper's);
 * a custom theme (e.g. loaded from a JSON file later) is just another spec.
 */
@Immutable
class OpenCordThemeSpec(
    val lightColors: ColorScheme,
    val darkColors: ColorScheme,
    val shapes: Shapes = tools.senko.opencord.ui.theme.Shapes,
    val typography: Typography = tools.senko.opencord.ui.theme.Typography,
)

val DefaultThemeSpec = OpenCordThemeSpec(lightColors = LightColors, darkColors = DarkColors)

/**
 * @param appearance the user's appearance settings (light/dark, dynamic color, pure black)
 * @param spec a custom theme; when set it's used instead of dynamic color
 */
@Composable
fun OpenCordTheme(
    appearance: AppearanceSettings = koinInject<AppearanceManager>().settings.collectAsState().value,
    spec: OpenCordThemeSpec? = null,
    content: @Composable () -> Unit,
) {
    val darkMode = when (appearance.themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val useDynamic = spec == null && appearance.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val themeSpec = spec ?: DefaultThemeSpec

    val baseColors = when {
        useDynamic -> {
            val context = LocalContext.current
            if (darkMode) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkMode -> themeSpec.darkColors
        else -> themeSpec.lightColors
    }
    val colorScheme = if (darkMode && appearance.pureBlack) baseColors.toPureBlack() else baseColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = themeSpec.typography,
        shapes = themeSpec.shapes,
        content = content,
    )
}

/**
 * Black background with the containers stepped up from it, so cards and sheets stay
 * distinguishable while most of an OLED screen is off.
 */
private fun ColorScheme.toPureBlack(): ColorScheme {
    // How far each container level is lifted towards its normal color
    fun lift(color: Color, amount: Float) = lerp(Color.Black, color, amount)
    return copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        // The chat background: kept nearly black
        surfaceContainerLow = lift(surfaceContainerLow, 0.15f),
        surfaceContainer = lift(surfaceContainer, 0.55f),
        surfaceContainerHigh = lift(surfaceContainerHigh, 0.65f),
        surfaceContainerHighest = lift(surfaceContainerHighest, 0.75f),
        surfaceVariant = lift(surfaceVariant, 0.75f),
    )
}
