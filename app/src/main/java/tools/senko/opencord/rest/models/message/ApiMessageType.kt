package tools.senko.opencord.rest.models.message

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(ApiMessageType.Serializer::class)
enum class ApiMessageType(val value: Int) {
    Unknown(-1),
    Default(0),
    GuildMemberJoin(7),
    Reply(19),

    /** A bot's reply to a slash command; shown like a regular message */
    ChatInputCommand(20),

    /** A bot's reply to a user or message context menu command */
    ContextMenuCommand(23);

    companion object Serializer : KSerializer<ApiMessageType> {
        override val descriptor: SerialDescriptor
            get() = PrimitiveSerialDescriptor("ApiMessageType", PrimitiveKind.INT)

        override fun deserialize(decoder: Decoder): ApiMessageType {
            return fromValue(decoder.decodeInt()) ?: Unknown
        }

        override fun serialize(encoder: Encoder, value: ApiMessageType) {
            encoder.encodeInt(value.value)
        }
    }
}

private val apiMessageTypeByValue = ApiMessageType.entries.associateBy { it.value }

fun ApiMessageType.Serializer.fromValue(value: Int): ApiMessageType? = apiMessageTypeByValue[value]
