package tools.senko.opencord.rest.models.user.settings

import tools.senko.opencord.domain.usersettings.DomainGuildFolder
import tools.senko.opencord.rest.models.ApiSnowflake
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiGuildFolder(
    @SerialName("guild_ids")
    val guildIds: List<ApiSnowflake>,

    @SerialName("id")
    val id: ApiSnowflake? = null,

    @SerialName("name")
    val name: String? = null,

    /** RGB */
    @SerialName("color")
    val color: Int? = null,
)

fun DomainGuildFolder.toApi(): ApiGuildFolder {
    return ApiGuildFolder(
        id = id?.let { ApiSnowflake(it) },
        guildIds = guildIds.map { ApiSnowflake(it) },
        name = name,
        color = color,
    )
}
