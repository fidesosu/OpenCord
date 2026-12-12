package tools.senko.opencord.domain.message

import tools.senko.opencord.rest.models.message.ApiMessageExtras
import tools.senko.opencord.rest.models.message.extras
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import com.github.materiiapps.partial.*
import tools.senko.opencord.BuildConfig
import tools.senko.opencord.db.entity.message.EntityMessage
import tools.senko.opencord.db.entity.message.toIdList
import tools.senko.opencord.domain.attachment.DomainAttachment
import tools.senko.opencord.domain.attachment.toDomain
import tools.senko.opencord.domain.embed.DomainEmbed
import tools.senko.opencord.domain.embed.toDomain
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.rest.models.message.ApiMessage
import tools.senko.opencord.rest.models.message.ApiMessagePartial
import tools.senko.opencord.rest.models.message.ApiMessageType
import tools.senko.opencord.rest.models.message.fromValue
import tools.senko.opencord.ui.util.toUnsafeImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlin.time.Instant

@Immutable
@Partialize(
    children = [
        DomainMessageRegular::class,
        DomainMessageMemberJoin::class,
        DomainMessageSystem::class,
        DomainMessageUnknown::class,
    ],
)
interface DomainMessage {
    @Required
    val id: Long

    @Required
    val channelId: Long

    val guildId: Long?
    val timestamp: Instant
    val pinned: Boolean
    val content: String
    val author: DomainUser

    @Skip
    val contentRendered: AnnotatedString

    @Skip
    val formattedTimestamp: String

    @Skip
    val isDeletable: Boolean
}

/**
 * Parses the markdown and formats the time now, off the main thread, instead of during the
 * first composition of the message (they're lazy, so this only does the work once)
 */
fun DomainMessage.prerender() {
    contentRendered
    formattedTimestamp
    if (this is DomainMessageRegular) {
        forwardRendered
        referencedMessage?.prerender()
    }
}

val DomainMessage.url: String
    get() = "${BuildConfig.URL_API}/${guildId ?: "@me"}/$channelId/$id"

fun ApiMessage.toDomain(): DomainMessage {
    return when (type) {
        ApiMessageType.Default, ApiMessageType.Reply,
        ApiMessageType.ChatInputCommand, ApiMessageType.ContextMenuCommand -> {
            DomainMessageRegular(
                id = id.value,
                channelId = channelId.value,
                guildId = guildId?.value,
                content = content,
                author = author.toDomain(),
                timestamp = timestamp,
                pinned = pinned,
                editedTimestamp = editedTimestamp,
                attachments = attachments.map { it.toDomain() }.toUnsafeImmutableList(),
                embeds = embeds.map { it.toDomain() }.toUnsafeImmutableList(),
                isReply = type == ApiMessageType.Reply,
                referencedMessage = referencedMessage?.toDomain(),
                mentionEveryone = mentionEveryone,
                mentions = mentions.map { it.toDomain() },
                mentionRoles = mentionRoles.map { it.value },
                extras = extras,
            )
        }
        ApiMessageType.GuildMemberJoin -> {
            DomainMessageMemberJoin(
                id = id.value,
                content = content,
                channelId = channelId.value,
                guildId = guildId?.value,
                timestamp = timestamp,
                pinned = pinned,
                author = author.toDomain(),
            )
        }
        else -> if (type.isSystem) DomainMessageSystem(
            id = id.value,
            content = content,
            channelId = channelId.value,
            guildId = guildId?.value,
            timestamp = timestamp,
            pinned = pinned,
            author = author.toDomain(),
            kind = type,
            mentions = mentions.map { it.toDomain() },
        ) else DomainMessageUnknown(
            id = id.value,
            content = content,
            channelId = channelId.value,
            guildId = guildId?.value,
            timestamp = timestamp,
            pinned = pinned,
            author = author.toDomain(),
        )
    }
}

fun ApiMessagePartial.toDomain(): DomainMessagePartial {
    return when (val type = type.getOrNull()) {
        ApiMessageType.Default, ApiMessageType.Reply,
        ApiMessageType.ChatInputCommand, ApiMessageType.ContextMenuCommand -> {
            DomainMessageRegularPartial(
                id = id.value,
                channelId = channelId.value,
                guildId = guildId.map { it?.value },
                content = content,
                author = author.map { it.toDomain() },
                timestamp = timestamp,
                pinned = pinned,
                editedTimestamp = editedTimestamp,
                attachments = attachments.map { it.map { it.toDomain() }.toUnsafeImmutableList() },
                embeds = embeds.map { it.map { it.toDomain() }.toUnsafeImmutableList() },
                isReply = partial(type == ApiMessageType.Reply),
                referencedMessage = referencedMessage.map { it?.toDomain() },
                mentionEveryone = mentionEveryone,
                mentions = mentions.map { it.map { it.toDomain() } },
                mentionRoles = mentionRoles.map { it.map { r -> r.value } },
                extras = partialExtras(),
            )
        }
        ApiMessageType.GuildMemberJoin -> {
            DomainMessageMemberJoinPartial(
                id = id.value,
                channelId = channelId.value,
                guildId = guildId.map { it?.value },
                content = content,
                author = author.map { it.toDomain() },
                timestamp = timestamp,
                pinned = pinned,
            )
        }
        else -> if (type?.isSystem == true) DomainMessageSystemPartial(
            id = id.value,
            channelId = channelId.value,
            guildId = guildId.map { it?.value },
            content = content,
            author = author.map { it.toDomain() },
            timestamp = timestamp,
            pinned = pinned,
            kind = partial(type),
            mentions = mentions.map { it.map { it.toDomain() } },
        ) else DomainMessageUnknownPartial(
            id = id.value,
            channelId = channelId.value,
            guildId = guildId.map { it?.value },
            content = content,
            author = author.map { it.toDomain() },
            timestamp = timestamp,
            pinned = pinned,
        )
    }
}

fun EntityMessage.toDomain(
    author: DomainUser,
    referencedMessage: DomainMessage?,
    embeds: List<DomainEmbed>?,
    attachments: List<DomainAttachment>?,
    mentions: List<DomainUser> = emptyList(),
): DomainMessage {
    return when (val type = ApiMessageType.fromValue(type)) {
        ApiMessageType.Default, ApiMessageType.Reply,
        ApiMessageType.ChatInputCommand, ApiMessageType.ContextMenuCommand -> {
            DomainMessageRegular(
                id = id,
                channelId = channelId,
                guildId = guildId,
                content = content,
                author = author,
                timestamp = Instant.fromEpochMilliseconds(timestamp),
                pinned = pinned,
                editedTimestamp = editedTimestamp?.let { Instant.fromEpochMilliseconds(it) },
                attachments = attachments?.toUnsafeImmutableList() ?: persistentListOf(),
                embeds = embeds?.toUnsafeImmutableList() ?: persistentListOf(),
                isReply = type == ApiMessageType.Reply,
                referencedMessage = referencedMessage,
                mentionEveryone = mentionsEveryone,
                mentions = mentions,
                mentionRoles = mentionRoleIds.toIdList(),
                extras = ApiMessageExtras.fromJson(extrasJson),
            )
        }
        ApiMessageType.GuildMemberJoin -> {
            DomainMessageMemberJoin(
                id = id,
                content = content,
                channelId = channelId,
                guildId = guildId,
                timestamp = Instant.fromEpochMilliseconds(timestamp),
                pinned = pinned,
                author = author,
            )
        }
        else -> if (type?.isSystem == true) DomainMessageSystem(
            id = id,
            content = content,
            channelId = channelId,
            guildId = guildId,
            timestamp = Instant.fromEpochMilliseconds(timestamp),
            pinned = pinned,
            author = author,
            kind = type,
            mentions = mentions,
        ) else DomainMessageUnknown(
            id = id,
            content = content,
            channelId = channelId,
            guildId = guildId,
            timestamp = Instant.fromEpochMilliseconds(timestamp),
            pinned = pinned,
            author = author,
        )
    }
}

/**
 * An update carries the optional parts only when they changed (polls getting their results,
 * a bot editing its buttons). Updates are full messages in practice, so the parts it lacks are gone.
 */
private fun ApiMessagePartial.partialExtras(): Partial<ApiMessageExtras?> {
    val present = listOf(
        messageReference, messageSnapshots, stickerItems, poll,
        components, flags, applicationId, interactionMetadata,
    ).any { it is Partial.Value }
    if (!present) return missing()
    return partial(
        ApiMessageExtras(
            reference = messageReference.getOrNull(),
            snapshots = messageSnapshots.getOrNull().orEmpty(),
            stickers = stickerItems.getOrNull().orEmpty(),
            poll = poll.getOrNull(),
            components = components.getOrNull().orEmpty(),
            flags = flags.getOrNull() ?: 0,
            applicationId = applicationId.getOrNull(),
            interaction = interactionMetadata.getOrNull() ?: interaction.getOrNull(),
        ).takeUnless { it.isEmpty },
    )
}
