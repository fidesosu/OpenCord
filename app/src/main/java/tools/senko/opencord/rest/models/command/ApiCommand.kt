package tools.senko.opencord.rest.models.command

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import tools.senko.opencord.rest.models.ApiSnowflake

/** The commands available somewhere, with the apps they belong to */
@Serializable
data class ApiCommandIndex(
    @SerialName("applications")
    val applications: List<ApiCommandApplication> = emptyList(),

    /** Kept as they came: sending a command includes it whole, unknown fields too */
    @SerialName("application_commands")
    val commands: List<JsonObject> = emptyList(),
)

@Serializable
data class ApiCommandApplication(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("name")
    val name: String = "",

    @SerialName("icon")
    val icon: String? = null,
)

@Serializable
data class ApiCommand(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("application_id")
    val applicationId: ApiSnowflake,

    @SerialName("version")
    val version: ApiSnowflake,

    /** 1 slash command, 2 user and 3 message context menu, 4 an activity's entry point */
    @SerialName("type")
    val type: Int = 1,

    @SerialName("name")
    val name: String,

    @SerialName("description")
    val description: String = "",

    @SerialName("options")
    val options: List<ApiCommandOption> = emptyList(),

    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,
)

@Serializable
data class ApiCommandOption(
    /** See [tools.senko.opencord.domain.command.DomainCommandOption.Type] */
    @SerialName("type")
    val type: Int,

    @SerialName("name")
    val name: String,

    @SerialName("description")
    val description: String = "",

    @SerialName("required")
    val required: Boolean = false,

    @SerialName("choices")
    val choices: List<ApiCommandChoice> = emptyList(),

    @SerialName("options")
    val options: List<ApiCommandOption> = emptyList(),

    @SerialName("channel_types")
    val channelTypes: List<Int> = emptyList(),

    @SerialName("min_value")
    val minValue: Double? = null,

    @SerialName("max_value")
    val maxValue: Double? = null,

    @SerialName("min_length")
    val minLength: Int? = null,

    @SerialName("max_length")
    val maxLength: Int? = null,

    @SerialName("autocomplete")
    val autocomplete: Boolean = false,
)

@Serializable
data class ApiCommandChoice(
    @SerialName("name")
    val name: String,

    @SerialName("value")
    val value: JsonPrimitive,
)
