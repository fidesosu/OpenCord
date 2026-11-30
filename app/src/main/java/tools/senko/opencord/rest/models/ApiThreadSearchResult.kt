package tools.senko.opencord.rest.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import tools.senko.opencord.rest.models.message.ApiMessage

@Serializable
data class ApiThreadSearchResult(
    @SerialName("threads")
    val threads: List<ApiChannel> = emptyList(),

    /** Forums: each post's first message */
    @SerialName("first_messages")
    val firstMessages: List<ApiMessage> = emptyList(),

    @SerialName("has_more")
    val hasMore: Boolean = false,
)
