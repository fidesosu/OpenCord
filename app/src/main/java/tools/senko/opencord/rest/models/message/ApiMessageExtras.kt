package tools.senko.opencord.rest.models.message

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tools.senko.opencord.rest.models.ApiAttachment
import tools.senko.opencord.rest.models.ApiSnowflake
import tools.senko.opencord.rest.models.embed.ApiEmbed

/**
 * The parts of a message that only some messages have (a forward, stickers, a poll). Kept
 * together so the cache can store them as one JSON column.
 */
@Serializable
data class ApiMessageExtras(
    @SerialName("message_reference")
    val reference: ApiMessageReference? = null,

    @SerialName("message_snapshots")
    val snapshots: List<ApiMessageSnapshot> = emptyList(),

    @SerialName("sticker_items")
    val stickers: List<ApiStickerItem> = emptyList(),

    @SerialName("poll")
    val poll: ApiPoll? = null,
) {
    val isEmpty: Boolean
        get() = reference == null && snapshots.isEmpty() && stickers.isEmpty() && poll == null

    fun toJson(): String = extrasJson.encodeToString(serializer(), this)

    companion object {
        private val extrasJson = Json { ignoreUnknownKeys = true }

        fun fromJson(json: String?): ApiMessageExtras? =
            json?.let { runCatching { extrasJson.decodeFromString(serializer(), it) }.getOrNull() }
    }
}

@Serializable
data class ApiMessageReference(
    /** 0 a reply, 1 a forward */
    @SerialName("type")
    val type: Int = 0,

    @SerialName("channel_id")
    val channelId: ApiSnowflake? = null,

    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,

    @SerialName("message_id")
    val messageId: ApiSnowflake? = null,
)

/** A forwarded message's copy */
@Serializable
data class ApiMessageSnapshot(
    @SerialName("message")
    val message: ApiSnapshotMessage,
)

@Serializable
data class ApiSnapshotMessage(
    @SerialName("content")
    val content: String = "",

    @SerialName("attachments")
    val attachments: List<ApiAttachment> = emptyList(),

    @SerialName("embeds")
    val embeds: List<ApiEmbed> = emptyList(),
)

@Serializable
data class ApiStickerItem(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("name")
    val name: String,

    /** 1 PNG, 2 APNG, 3 Lottie, 4 GIF */
    @SerialName("format_type")
    val formatType: Int = 1,
)

@Serializable
data class ApiPoll(
    @SerialName("question")
    val question: ApiPollMedia,

    @SerialName("answers")
    val answers: List<ApiPollAnswer> = emptyList(),

    /** ISO 8601 */
    @SerialName("expiry")
    val expiry: String? = null,

    @SerialName("allow_multiselect")
    val allowMultiselect: Boolean = false,

    @SerialName("results")
    val results: ApiPollResults? = null,
)

@Serializable
data class ApiPollMedia(
    @SerialName("text")
    val text: String? = null,

    @SerialName("emoji")
    val emoji: ApiPollEmoji? = null,
)

@Serializable
data class ApiPollEmoji(
    @SerialName("id")
    val id: ApiSnowflake? = null,

    @SerialName("name")
    val name: String? = null,
)

@Serializable
data class ApiPollAnswer(
    @SerialName("answer_id")
    val answerId: Int,

    @SerialName("poll_media")
    val media: ApiPollMedia,
)

@Serializable
data class ApiPollResults(
    @SerialName("is_finalized")
    val finalized: Boolean = false,

    @SerialName("answer_counts")
    val counts: List<ApiPollAnswerCount> = emptyList(),
)

@Serializable
data class ApiPollAnswerCount(
    @SerialName("id")
    val id: Int,

    @SerialName("count")
    val count: Int,

    @SerialName("me_voted")
    val meVoted: Boolean = false,
)
