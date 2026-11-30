package tools.senko.opencord.rest.body

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Marks a channel read up to a message, like the official clients do when a channel is viewed */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class AckBody(
    @SerialName("token")
    @EncodeDefault
    val token: String? = null,

    /** Days since the Discord epoch (2015-01-01) */
    @SerialName("last_viewed")
    val lastViewed: Int,
) {
    companion object {
        private const val DISCORD_EPOCH_MS = 1420070400000L
        private const val DAY_MS = 86_400_000L

        fun now() = AckBody(lastViewed = ((System.currentTimeMillis() - DISCORD_EPOCH_MS) / DAY_MS).toInt())
    }
}
