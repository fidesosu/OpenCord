package tools.senko.opencord.rest.models.emoji

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.rest.models.ApiSnowflake

/** A guild's custom emoji, as listed in the guild */
@Serializable
data class ApiGuildEmoji(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("name")
    val name: String,

    @SerialName("animated")
    val animated: Boolean = false,

    /** False when the guild lost the boosts the emoji needs */
    @SerialName("available")
    val available: Boolean = true,
)

fun ApiGuildEmoji.toDomain() = DomainGuildEmoji(id = id.value, name = name, animated = animated)

