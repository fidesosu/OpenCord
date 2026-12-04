package tools.senko.opencord.rest.body

import tools.senko.opencord.rest.models.ApiSnowflake
import tools.senko.opencord.util.NonceGenerator
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class MessageBody(
    val content: String,
    val flags: Int = 0,
    val tts: Boolean = false,

    @EncodeDefault
    @SerialName("sticker_ids")
    val stickers: List<ApiSnowflake> = emptyList(),

    @EncodeDefault
    val nonce: String = NonceGenerator.nowSnowflake(),

    /** The message this one replies to */
    @SerialName("message_reference")
    val messageReference: MessageReferenceBody? = null,

    /** Only sent with replies, to choose whether the replied-to user is pinged */
    @SerialName("allowed_mentions")
    val allowedMentions: AllowedMentionsBody? = null,

    /** Files uploaded beforehand (see AttachmentUploadsBody) */
    @SerialName("attachments")
    val attachments: List<MessageAttachmentBody>? = null,
)

@Serializable
data class MessageReferenceBody(
    @SerialName("channel_id")
    val channelId: String,

    @SerialName("message_id")
    val messageId: String,

    @SerialName("guild_id")
    val guildId: String? = null,

    /** null (0) for a reply, [TYPE_FORWARD] for a forward */
    @SerialName("type")
    val type: Int? = null,
) {
    companion object {
        const val TYPE_FORWARD = 1
    }
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class AllowedMentionsBody(
    @EncodeDefault
    @SerialName("parse")
    val parse: List<String> = listOf("users", "roles", "everyone"),

    @EncodeDefault
    @SerialName("replied_user")
    val repliedUser: Boolean = true,
)

@Serializable
data class MessageEditBody(
    @SerialName("content")
    val content: String,
)
