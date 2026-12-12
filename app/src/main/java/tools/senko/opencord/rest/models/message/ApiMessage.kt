package tools.senko.opencord.rest.models.message

import com.github.materiiapps.partial.Partialize
import com.github.materiiapps.partial.Required
import tools.senko.opencord.domain.message.DomainMessage
import tools.senko.opencord.domain.message.DomainMessageMemberJoin
import tools.senko.opencord.domain.message.DomainMessageSystem
import tools.senko.opencord.domain.message.DomainMessageRegular
import tools.senko.opencord.rest.models.ApiAttachment
import tools.senko.opencord.rest.models.ApiSnowflake
import tools.senko.opencord.rest.models.embed.ApiEmbed
import tools.senko.opencord.rest.models.embed.toApi
import tools.senko.opencord.rest.models.reaction.ApiReaction
import tools.senko.opencord.rest.models.toApi
import tools.senko.opencord.rest.models.user.ApiUser
import tools.senko.opencord.rest.models.user.toApi
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Partialize
data class ApiMessage(
    @Required
    @SerialName("id")
    val id: ApiSnowflake,

    @Required
    @SerialName("channel_id")
    val channelId: ApiSnowflake,

    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,

    @SerialName("timestamp")
    val timestamp: Instant,

    @SerialName("pinned")
    val pinned: Boolean,

    @SerialName("edited_timestamp")
    val editedTimestamp: Instant?,

    @SerialName("content")
    val content: String,

    @SerialName("author")
    val author: ApiUser,

    @SerialName("attachments")
    val attachments: List<ApiAttachment>,

    @SerialName("embeds")
    val embeds: List<ApiEmbed>,

    @SerialName("type")
    val type: ApiMessageType,

    @SerialName("referenced_message")
    val referencedMessage: ApiMessage? = null,

    @SerialName("mention_everyone")
    val mentionEveryone: Boolean,

    @SerialName("mention_roles")
    val mentionRoles: List<ApiSnowflake> = emptyList(),

    @SerialName("mentions")
    val mentions: List<ApiUser>,

    @SerialName("reactions")
    val reactions: List<ApiReaction>? = null,

    @SerialName("message_reference")
    val messageReference: ApiMessageReference? = null,

    @SerialName("message_snapshots")
    val messageSnapshots: List<ApiMessageSnapshot>? = null,

    @SerialName("sticker_items")
    val stickerItems: List<ApiStickerItem>? = null,

    @SerialName("poll")
    val poll: ApiPoll? = null,

    @SerialName("components")
    val components: List<ApiComponent>? = null,

    /** See [ApiMessageFlags] */
    @SerialName("flags")
    val flags: Int? = null,

    /** The bot that sent it, for interaction responses (their author can be a webhook) */
    @SerialName("application_id")
    val applicationId: ApiSnowflake? = null,

    @SerialName("interaction_metadata")
    val interactionMetadata: ApiInteractionMetadata? = null,

    /** The older form of [interactionMetadata], still sent alongside it */
    @SerialName("interaction")
    val interaction: ApiInteractionMetadata? = null,

    // Only present on messages sent by self from gateway
    @SerialName("nonce")
    val nonce: String? = null,
)

fun DomainMessage.toApi(): ApiMessage {
    return when (this) {
        is DomainMessageRegular -> ApiMessage(
            id = ApiSnowflake(id),
            channelId = ApiSnowflake(channelId),
            timestamp = timestamp,
            pinned = pinned,
            editedTimestamp = editedTimestamp,
            content = content,
            author = author.toApi(),
            attachments = attachments.map { it.toApi() },
            embeds = embeds.map { it.toApi() },
            type = if (isReply) ApiMessageType.Reply else ApiMessageType.Default,
            referencedMessage = referencedMessage?.toApi(),
            mentionEveryone = mentionEveryone,
            mentionRoles = mentionRoles.map { ApiSnowflake(it) },
            mentions = mentions.map { it.toApi() },
            messageReference = extras?.reference,
            messageSnapshots = extras?.snapshots,
            stickerItems = extras?.stickers,
            poll = extras?.poll,
            components = extras?.components,
            flags = extras?.flags,
            applicationId = extras?.applicationId,
            interactionMetadata = extras?.interaction,
        )
        is DomainMessageSystem -> ApiMessage(
            id = ApiSnowflake(id),
            channelId = ApiSnowflake(channelId),
            timestamp = timestamp,
            pinned = pinned,
            editedTimestamp = null,
            content = content,
            author = author.toApi(),
            attachments = emptyList(),
            embeds = emptyList(),
            type = kind,
            referencedMessage = null,
            mentionEveryone = false,
            mentions = mentions.map { it.toApi() },
        )
        is DomainMessageMemberJoin -> ApiMessage(
            id = ApiSnowflake(id),
            channelId = ApiSnowflake(channelId),
            timestamp = timestamp,
            pinned = pinned,
            editedTimestamp = null,
            content = content,
            author = author.toApi(),
            attachments = emptyList(),
            embeds = emptyList(),
            type = ApiMessageType.GuildMemberJoin,
            referencedMessage = null,
            mentionEveryone = false,
            mentions = emptyList(),
        )
        else -> ApiMessage(
            id = ApiSnowflake(id),
            channelId = ApiSnowflake(channelId),
            timestamp = timestamp,
            pinned = pinned,
            editedTimestamp = null,
            content = content,
            author = author.toApi(),
            attachments = emptyList(),
            embeds = emptyList(),
            type = ApiMessageType.Unknown,
            referencedMessage = null,
            mentionEveryone = false,
            mentions = emptyList(),
        )
    }
}

/** The message's optional parts, or null when it has none */
val ApiMessage.extras: ApiMessageExtras?
    get() = ApiMessageExtras(
        reference = messageReference,
        snapshots = messageSnapshots.orEmpty(),
        stickers = stickerItems.orEmpty(),
        poll = poll,
        components = components.orEmpty(),
        flags = flags ?: 0,
        applicationId = applicationId,
        interaction = interactionMetadata ?: interaction,
    ).takeUnless { it.isEmpty }
