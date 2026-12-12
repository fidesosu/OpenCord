package tools.senko.opencord.gateway.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import tools.senko.opencord.rest.models.ApiSnowflake
import tools.senko.opencord.rest.models.message.ApiComponent

/** INTERACTION_CREATE, INTERACTION_SUCCESS and INTERACTION_FAILURE: which interaction got where */
@Serializable
data class InteractionStateData(
    @SerialName("id")
    val id: ApiSnowflake? = null,

    /** The nonce the interaction was sent with */
    @SerialName("nonce")
    val nonce: String? = null,
)

/** A bot answered an interaction with a form */
@Serializable
data class InteractionModalData(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("nonce")
    val nonce: String? = null,

    @SerialName("channel_id")
    val channelId: ApiSnowflake? = null,

    @SerialName("custom_id")
    val customId: String,

    @SerialName("title")
    val title: String,

    @SerialName("components")
    val components: List<ApiComponent> = emptyList(),

    @SerialName("application")
    val application: InteractionApplication,
)

@Serializable
data class InteractionApplication(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("name")
    val name: String = "",

    @SerialName("icon")
    val icon: String? = null,
)

/** Suggestions for the option being typed in a slash command */
@Serializable
data class AutocompleteResponseData(
    @SerialName("nonce")
    val nonce: String? = null,

    @SerialName("choices")
    val choices: List<AutocompleteChoice> = emptyList(),
)

@Serializable
data class AutocompleteChoice(
    @SerialName("name")
    val name: String,

    /** A string, integer or number, kept as it came */
    @SerialName("value")
    val value: kotlinx.serialization.json.JsonPrimitive,
)
