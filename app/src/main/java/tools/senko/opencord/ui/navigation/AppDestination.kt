package tools.senko.opencord.ui.navigation

import android.app.Activity
import android.os.Parcelable
import androidx.compose.runtime.Immutable
import tools.senko.opencord.ui.util.topDestination
import dev.olshevski.navigation.reimagined.NavController
import dev.olshevski.navigation.reimagined.pop
import dev.olshevski.navigation.reimagined.popUpTo
import dev.olshevski.navigation.reimagined.replaceAll
import kotlinx.parcelize.Parcelize

@Parcelize
sealed interface AppDestination : Parcelable {
    @Parcelize
    object Main : AppDestination

    @Parcelize
    object Settings : AppDestination

    @Parcelize
    object Mentions : AppDestination

    @Parcelize
    object Friends : AppDestination

    @Parcelize
    object Search : AppDestination

    @Parcelize
    data class Pins(val data: PinsScreenData) : AppDestination

    @Parcelize
    data class MediaViewer(val data: tools.senko.opencord.ui.screens.media.MediaViewerData) : AppDestination
}

@Parcelize
@Immutable
data class PinsScreenData(
    val channelId: Long,
) : Parcelable

/**
 * Goes back to the chat. Pops to the Main entry already on the stack rather than replacing it:
 * a new entry gets a new ChatViewModel, while the old one, still closing, takes the request
 * meant for the chat (opening a channel, jumping to a message) and it's lost.
 */
fun NavController<AppDestination>.toChat() {
    if (topDestination() == AppDestination.Main) return
    if (!popUpTo { it == AppDestination.Main }) replaceAll(AppDestination.Main)
}

fun NavController<AppDestination>.back(activity: Activity) {
    val top = topDestination()

    if (top == AppDestination.Main) {
        activity.finish()
    } else if (backstack.entries.size > 1) {
        pop()
    } else {
        replaceAll(AppDestination.Main)
    }
}
