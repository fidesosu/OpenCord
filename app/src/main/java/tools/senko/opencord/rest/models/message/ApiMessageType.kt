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
    RecipientAdd(1),
    RecipientRemove(2),
    Call(3),
    ChannelNameChange(4),
    ChannelIconChange(5),
    ChannelPinnedMessage(6),
    GuildMemberJoin(7),
    GuildBoost(8),
    GuildBoostTier1(9),
    GuildBoostTier2(10),
    GuildBoostTier3(11),
    ChannelFollowAdd(12),
    ThreadCreated(18),
    Reply(19),

    /** A bot's reply to a slash command; shown like a regular message */
    ChatInputCommand(20),

    /** A bot's reply to a user or message context menu command */
    ContextMenuCommand(23),

    StageStart(27),
    StageEnd(28),
    StageSpeaker(29),
    StageTopic(31);

    /** Shown as a one-line notice instead of a regular message (see DomainMessageSystem) */
    val isSystem: Boolean
        get() = this in SYSTEM_TYPES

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

private val SYSTEM_TYPES = setOf(
    ApiMessageType.RecipientAdd, ApiMessageType.RecipientRemove, ApiMessageType.Call,
    ApiMessageType.ChannelNameChange, ApiMessageType.ChannelIconChange,
    ApiMessageType.ChannelPinnedMessage, ApiMessageType.GuildBoost, ApiMessageType.GuildBoostTier1,
    ApiMessageType.GuildBoostTier2, ApiMessageType.GuildBoostTier3, ApiMessageType.ChannelFollowAdd,
    ApiMessageType.ThreadCreated, ApiMessageType.StageStart, ApiMessageType.StageEnd,
    ApiMessageType.StageSpeaker, ApiMessageType.StageTopic,
)

private val apiMessageTypeByValue = ApiMessageType.entries.associateBy { it.value }

fun ApiMessageType.Serializer.fromValue(value: Int): ApiMessageType? = apiMessageTypeByValue[value]
