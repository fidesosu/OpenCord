package tools.senko.opencord.rest.models.activity

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import tools.senko.opencord.domain.activity.DomainActivityTimestamp

@Serializable
data class ApiActivityTimestamp(
    @Serializable(with = NumberOrStringSerializer::class)
    val start: String? = null,

    @Serializable(with = NumberOrStringSerializer::class)
    val end: String? = null,
)

/** Discord sends activity timestamps as numbers in some places and as strings in others */
object NumberOrStringSerializer : KSerializer<String?> {
    override val descriptor = PrimitiveSerialDescriptor("NumberOrString", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String? {
        if (decoder is JsonDecoder) {
            val element = decoder.decodeJsonElement()
            return (element as? JsonPrimitive)?.takeUnless { it.content == "null" }?.content
        }
        return decoder.decodeString()
    }

    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value)
    }
}

fun DomainActivityTimestamp.toApi(): ApiActivityTimestamp {
    return ApiActivityTimestamp(
        start = start?.toEpochMilliseconds()?.toString(),
        end = end?.toEpochMilliseconds()?.toString(),
    )
}
