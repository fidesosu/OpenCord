package tools.senko.opencord.gateway.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import tools.senko.opencord.rest.models.ApiSnowflake
import tools.senko.opencord.rest.models.emoji.ApiGuildEmoji

/** GUILD_EMOJIS_UPDATE: the guild's whole emoji list after a change */
@Serializable
data class GuildEmojisUpdateData(
    @SerialName("guild_id")
    val guildId: ApiSnowflake,

    @SerialName("emojis")
    val emojis: List<ApiGuildEmoji>,
)
