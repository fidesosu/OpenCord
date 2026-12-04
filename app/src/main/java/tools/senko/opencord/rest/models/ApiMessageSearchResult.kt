package tools.senko.opencord.rest.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import tools.senko.opencord.rest.models.message.ApiMessage

@Serializable
data class ApiMessageSearchResult(
    @SerialName("total_results")
    val totalResults: Int = 0,

    /** One list per hit; the hit is the first message in it */
    @SerialName("messages")
    val messages: List<List<ApiMessage>> = emptyList(),
)
