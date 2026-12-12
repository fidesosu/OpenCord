package tools.senko.opencord.ui.components.attachment

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tools.senko.opencord.R

/** The small "GIF" label on a GIF that waits for a tap to move */
@Composable
fun BoxScope.GifBadge() {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = Color.Black.copy(alpha = 0.6f),
        contentColor = Color.White,
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(6.dp),
    ) {
        Text(
            text = stringResource(R.string.display_gif_badge),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

/** Blurs media Discord flagged as explicit while [hidden] (Android 12+; [ExplicitOverlay] covers it before) */
fun Modifier.explicitBlur(hidden: Boolean): Modifier =
    if (hidden && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) blur(48.dp) else this

/** Over blurred explicit media: a note, and tapping it shows the media */
@Composable
fun BoxScope.ExplicitOverlay(onReveal: () -> Unit) {
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        modifier = Modifier
            .matchParentSize()
            .background(if (canBlur) Color.Black.copy(alpha = 0.35f) else Color(0xFF202020))
            .clickable(onClick = onReveal)
            .padding(8.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_visibility),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = stringResource(R.string.display_explicit_cover),
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
    }
}

/** Whether explicit media keyed by [key] is still hidden; [reveal] shows it until it scrolls far away */
@Composable
fun rememberExplicitState(covered: Boolean, key: Any?): ExplicitState {
    var revealed by rememberSaveable(key) { mutableStateOf(false) }
    return ExplicitState(hidden = covered && !revealed, reveal = { revealed = true })
}

class ExplicitState(val hidden: Boolean, val reveal: () -> Unit)
