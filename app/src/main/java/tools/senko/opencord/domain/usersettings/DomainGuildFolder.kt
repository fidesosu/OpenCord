package tools.senko.opencord.domain.usersettings

import androidx.compose.runtime.Immutable
import tools.senko.opencord.rest.models.user.settings.ApiGuildFolder

@Immutable
data class DomainGuildFolder(
    val id: Long?,
    val guildIds: List<Long>,
    val name: String?,
    /** RGB, null for the default color */
    val color: Int?,
)

fun ApiGuildFolder.toDomain(): DomainGuildFolder {
    return DomainGuildFolder(
        id = id?.value,
        guildIds = guildIds.map { it.value },
        name = name,
        color = color,
    )
}
