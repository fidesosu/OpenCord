package tools.senko.opencord.ui.navigation

import android.app.Activity
import android.os.Parcelable
import tools.senko.opencord.ui.util.topDestination
import dev.olshevski.navigation.reimagined.NavController
import dev.olshevski.navigation.reimagined.pop
import dev.olshevski.navigation.reimagined.replaceAll
import kotlinx.parcelize.Parcelize

@Parcelize
sealed interface LoginDestination : Parcelable {
    @Parcelize
    object Login : LoginDestination

    @Parcelize
    object Landing : LoginDestination
}

fun NavController<LoginDestination>.back(activity: Activity) {
    val top = topDestination()

    if (top == LoginDestination.Landing) {
        activity.finish()
    } else if (backstack.entries.size > 1) {
        pop()
    } else {
        replaceAll(LoginDestination.Landing)
    }
}
