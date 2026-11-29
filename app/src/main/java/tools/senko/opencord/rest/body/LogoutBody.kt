package tools.senko.opencord.rest.body

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The push notification providers to unregister; this client registers none */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class LogoutBody(
    @SerialName("provider")
    @EncodeDefault
    val provider: String? = null,

    @SerialName("voip_provider")
    @EncodeDefault
    val voipProvider: String? = null,
)
