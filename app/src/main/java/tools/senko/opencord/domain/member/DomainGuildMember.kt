package tools.senko.opencord.domain.member

import androidx.compose.runtime.Immutable
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.rest.models.ApiGuildMember
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl

@Immutable
data class DomainGuildMember(
    val user: DomainUser?,
    val nick: String? = null,
    val avatarUrl: String? = null,
)

fun ApiGuildMember.toDomain(): DomainGuildMember {
    val avatarUrl = user?.let { user ->
        avatar
            ?.let { DiscordCdnServiceImpl.getUserAvatarUrl(user.id.value, it) }
            ?: DomainUser.defaultAvatarUrl(user.id.value, user.discriminator)
    }
    return DomainGuildMember(
        user = user?.toDomain(),
        nick = nick,
        avatarUrl = avatarUrl,
    )
}
