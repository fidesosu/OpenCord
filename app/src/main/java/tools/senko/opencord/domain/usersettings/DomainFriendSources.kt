package tools.senko.opencord.domain.usersettings

import androidx.compose.runtime.Immutable
import tools.senko.opencord.rest.models.user.settings.ApiFriendSources

@Immutable
data class DomainFriendSources(
    val all: Boolean,
    val mutualFriends: Boolean,
    val mutualGuilds: Boolean,
)

fun ApiFriendSources.toDomain(): DomainFriendSources {
    return DomainFriendSources(
        all = (all ?: false) && mutualFriends == null && mutualGuilds == null,
        mutualFriends = mutualFriends ?: false,
        mutualGuilds = mutualGuilds ?: false,
    )
}
