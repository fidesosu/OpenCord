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

    /** Set when the user marked the channel unread themselves */
    @SerialName("manual")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val manual: Boolean? = null,

    @SerialName("mention_count")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val mentionCount: Int? = null,
) {
    companion object {
        private const val DISCORD_EPOCH_MS = 1420070400000L
        private const val DAY_MS = 86_400_000L

        fun now() = AckBody(lastViewed = ((System.currentTimeMillis() - DISCORD_EPOCH_MS) / DAY_MS).toInt())
    }
}

/** Marks several channels read at once (a whole server) */
@Serializable
data class AckBulkBody(
    @SerialName("read_states")
    val readStates: List<AckBulkEntry>,
)

@Serializable
data class AckBulkEntry(
    @SerialName("channel_id")
    val channelId: String,

    @SerialName("message_id")
    val messageId: String,

    @SerialName("read_state_type")
    val readStateType: Int = 0,
)
