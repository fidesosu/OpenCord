package tools.senko.opencord.ui.components.emoji

import android.view.ContextThemeWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.emoji2.emojipicker.EmojiPickerView

/**
 * Picks a (unicode) emoji: categories, recents and skin tones, from AndroidX's emoji picker.
 * Custom guild emoji aren't included yet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmojiPickerSheet(
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // The picker is a View and styles itself from its Context's theme, so give it one that
    // matches the app's light/dark colors (not the system setting, which may differ)
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        AndroidView(
            factory = { context ->
                val theme = if (dark) {
                    androidx.appcompat.R.style.Theme_AppCompat_NoActionBar
                } else {
                    androidx.appcompat.R.style.Theme_AppCompat_Light_NoActionBar
                }
                EmojiPickerView(ContextThemeWrapper(context, theme)).apply {
                    emojiGridColumns = 8
                    setOnEmojiPickedListener { onPick(it.emoji) }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .navigationBarsPadding(),
        )
    }
}
