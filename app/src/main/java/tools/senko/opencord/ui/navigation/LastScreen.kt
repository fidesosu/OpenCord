package tools.senko.opencord.ui.navigation

import android.content.Context
import androidx.core.content.edit

/**
 * The screen open when the app was last used, so it opens there again. The chat underneath
 * restores its own channel (PersistentDataManager); this is the screen on top of it, if any.
 * The media viewer isn't restored: its links expire, and it's a quick look rather than a place.
 */
object LastScreen {
    private const val PREFS = "navigation"
    private const val KEY = "last_screen"

    fun restore(context: Context): List<AppDestination> {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        val top = when {
            saved == "settings" -> AppDestination.Settings
            saved == "mentions" -> AppDestination.Mentions
            saved == "friends" -> AppDestination.Friends
            saved?.startsWith("pins:") == true -> saved.removePrefix("pins:").toLongOrNull()
                ?.let { AppDestination.Pins(PinsScreenData(it)) }
            else -> null
        }
        return listOfNotNull(AppDestination.Main, top)
    }

    fun save(context: Context, destination: AppDestination) {
        val value = when (destination) {
            AppDestination.Main -> null
            AppDestination.Settings -> "settings"
            AppDestination.Mentions -> "mentions"
            AppDestination.Friends -> "friends"
            // An emptied search isn't worth reopening; the chat under it is
            AppDestination.Search -> null
            is AppDestination.Pins -> "pins:${destination.data.channelId}"
            // Keep whatever was under it
            is AppDestination.MediaViewer -> return
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY, value) }
    }
}
