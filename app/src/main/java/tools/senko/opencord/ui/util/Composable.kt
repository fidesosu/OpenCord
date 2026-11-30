@file:Suppress("NOTHING_TO_INLINE")

package tools.senko.opencord.ui.util

import androidx.compose.runtime.Composable

// Slot helpers: return a composable slot only when there's something to show.
// These deliberately don't `remember` anything: the slot must always render the current
// receiver and block, and an unkeyed remember kept showing the first value it saw
// (e.g. a message's old content after it was edited).

@Composable
inline fun Boolean.ifComposable(
    crossinline block: @Composable () -> Unit,
): (@Composable () -> Unit)? {
    return if (this) {
        { block() }
    } else {
        null
    }
}

@Composable
inline fun <T> T?.ifNotNullComposable(
    crossinline block: @Composable (T) -> Unit,
): (@Composable () -> Unit)? {
    val value = this ?: return null
    return { block(value) }
}

@Composable
inline fun <L : Collection<I>, I> L.ifNotEmptyComposable(
    crossinline block: @Composable (L) -> Unit,
): (@Composable () -> Unit)? {
    if (isEmpty()) return null
    val value = this
    return { block(value) }
}

@Composable
inline fun <T : CharSequence> T.ifNotEmptyComposable(
    crossinline block: @Composable (T) -> Unit,
): (@Composable () -> Unit)? {
    if (isEmpty()) return null
    val value = this
    return { block(value) }
}
