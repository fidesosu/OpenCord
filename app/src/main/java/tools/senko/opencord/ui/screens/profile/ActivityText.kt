package tools.senko.opencord.ui.screens.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import tools.senko.opencord.R
import tools.senko.opencord.domain.activity.ActivityType
import tools.senko.opencord.domain.activity.types.DomainActivityCustom
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji
import tools.senko.opencord.store.DomainPresence

/**
 * One line about what someone is doing: their custom status, or else their first activity
 * ("Playing X"). Null when there's nothing to show.
 */
@Composable
fun activityText(presence: DomainPresence?): String? {
    val activities = presence?.activities ?: return null
    val custom = activities.firstNotNullOfOrNull { it as? DomainActivityCustom }
    if (custom != null) {
        val emoji = (custom.emoji as? DomainUnicodeEmoji)?.emoji
        val text = listOfNotNull(emoji, custom.status?.takeIf { it.isNotBlank() }).joinToString(" ")
        if (text.isNotEmpty()) return text
    }
    val activity = activities.firstOrNull { it.type != ActivityType.Custom } ?: return null
    return when (activity.type) {
        ActivityType.Game -> stringResource(R.string.activity_playing, activity.name)
        ActivityType.Streaming -> stringResource(R.string.activity_streaming, activity.name)
        ActivityType.Listening -> stringResource(R.string.activity_listening, activity.name)
        ActivityType.Watching -> stringResource(R.string.activity_watching, activity.name)
        ActivityType.Competing -> stringResource(R.string.activity_competing, activity.name)
        else -> null
    }
}
