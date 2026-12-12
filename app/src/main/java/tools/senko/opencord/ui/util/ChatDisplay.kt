package tools.senko.opencord.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import org.koin.compose.koinInject
import tools.senko.opencord.store.ChatDisplayPrefs
import tools.senko.opencord.store.ChatDisplayStore

/**
 * How messages are shown, provided by the chat (from [rememberChatDisplay]) so each message part
 * doesn't collect the settings itself. Null outside of a chat.
 */
val LocalChatDisplay = compositionLocalOf<ChatDisplayPrefs?> { null }

/** The display settings in effect: the chat's, or collected here outside of one (pins, mentions) */
val chatDisplay: ChatDisplayPrefs
    @Composable
    get() = LocalChatDisplay.current ?: rememberChatDisplay()

/** The current display settings, collected once for everything inside it */
@Composable
fun rememberChatDisplay(): ChatDisplayPrefs {
    val store: ChatDisplayStore = koinInject()
    val prefs by store.prefs.collectAsState()
    return prefs
}
