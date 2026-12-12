package tools.senko.opencord.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject
import tools.senko.opencord.store.UserSettingsStore

/**
 * Discord's developer mode, which decides whether "Copy ID" is offered. Off until the settings
 * arrive with READY, like the official client before it knows.
 */
@Composable
fun rememberDeveloperMode(): Boolean {
    val store: UserSettingsStore = koinInject()
    val flow = remember(store) {
        store.observeUserSettings().map { it.developerMode }.distinctUntilChanged()
    }
    val developerMode by flow.collectAsState(initial = false)
    return developerMode
}
