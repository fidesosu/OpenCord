package tools.senko.opencord.domain.message

import androidx.compose.runtime.Immutable
import tools.senko.opencord.rest.models.message.ApiComponent
import tools.senko.opencord.rest.models.message.ApiComponentEmoji
import tools.senko.opencord.rest.models.message.ApiMessageExtras
import tools.senko.opencord.rest.models.message.ApiUnfurledMedia
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl

/** A bot message's components: rows of buttons and selects, or the newer layout components */
@Immutable
sealed interface DomainComponent {
    @Immutable
    data class ActionRow(val children: List<DomainComponent>) : DomainComponent

    @Immutable
    data class Button(
        val customId: String?,
        val style: Style,
        val label: String?,
        val emoji: Emoji?,
        /** Link buttons only */
        val url: String?,
        val disabled: Boolean,
    ) : DomainComponent {
        enum class Style { Primary, Secondary, Success, Danger, Link, Premium }
    }

    @Immutable
    data class Select(
        val kind: Kind,
        val customId: String,
        val placeholder: String?,
        val minValues: Int,
        val maxValues: Int,
        val options: List<Option>,
        val disabled: Boolean,
    ) : DomainComponent {
        /** Only [Kind.Text] selects list their options; the others pick users, roles or channels */
        enum class Kind(val type: Int) { Text(3), User(5), Role(6), Mentionable(7), Channel(8) }

        @Immutable
        data class Option(
            val label: String,
            val value: String,
            val description: String?,
            val emoji: Emoji?,
            val default: Boolean,
        )
    }

    @Immutable
    data class TextDisplay(val content: String) : DomainComponent

    /** Text beside a button or a thumbnail */
    @Immutable
    data class Section(val children: List<DomainComponent>, val accessory: DomainComponent?) : DomainComponent

    @Immutable
    data class Thumbnail(val media: Media, val description: String?, val spoiler: Boolean) : DomainComponent

    @Immutable
    data class MediaGallery(val items: List<Thumbnail>) : DomainComponent

    @Immutable
    data class File(val media: Media, val name: String?, val size: Long?, val spoiler: Boolean) : DomainComponent

    @Immutable
    data class Separator(val divider: Boolean, val large: Boolean) : DomainComponent

    @Immutable
    data class Container(val children: List<DomainComponent>, val accentColor: Int?, val spoiler: Boolean) : DomainComponent

    /** A kind OpenCord doesn't know; not shown */
    @Immutable
    data class Unknown(val type: Int) : DomainComponent

    @Immutable
    data class Emoji(val id: Long?, val name: String?, val animated: Boolean) {
        /** The picture for custom emoji; unicode ones are shown as text ([name]) */
        val url: String? get() = id?.let { DiscordCdnServiceImpl.getGuildEmojiUrl(it, animated) }
    }

    @Immutable
    data class Media(val url: String, val proxyUrl: String?, val width: Int?, val height: Int?, val contentType: String?) {
        val isVideo: Boolean get() = contentType?.startsWith("video/") == true
    }

    companion object {
        const val ACTION_ROW = 1
        const val BUTTON = 2
        const val SECTION = 9
        const val TEXT_DISPLAY = 10
        const val THUMBNAIL = 11
        const val MEDIA_GALLERY = 12
        const val FILE = 13
        const val SEPARATOR = 14
        const val CONTAINER = 17
    }
}

fun ApiComponent.toDomain(): DomainComponent = when (type) {
    DomainComponent.ACTION_ROW -> DomainComponent.ActionRow(components.map { it.toDomain() })
    DomainComponent.BUTTON -> DomainComponent.Button(
        customId = customId,
        style = when (style) {
            1 -> DomainComponent.Button.Style.Primary
            3 -> DomainComponent.Button.Style.Success
            4 -> DomainComponent.Button.Style.Danger
            5 -> DomainComponent.Button.Style.Link
            6 -> DomainComponent.Button.Style.Premium
            else -> DomainComponent.Button.Style.Secondary
        },
        label = label,
        emoji = emoji?.toDomain(),
        url = url,
        disabled = disabled,
    )
    in DomainComponent.Select.Kind.entries.map { it.type } -> DomainComponent.Select(
        kind = DomainComponent.Select.Kind.entries.first { it.type == type },
        customId = customId.orEmpty(),
        placeholder = placeholder,
        minValues = minValues ?: 1,
        maxValues = maxValues ?: 1,
        options = options.map {
            DomainComponent.Select.Option(it.label, it.value, it.description, it.emoji?.toDomain(), it.default)
        },
        disabled = disabled,
    )
    DomainComponent.TEXT_DISPLAY -> DomainComponent.TextDisplay(content.orEmpty())
    DomainComponent.SECTION -> DomainComponent.Section(components.map { it.toDomain() }, accessory?.toDomain())
    DomainComponent.THUMBNAIL -> media?.let { DomainComponent.Thumbnail(it.toDomain(), description, spoiler) }
        ?: DomainComponent.Unknown(type)
    DomainComponent.MEDIA_GALLERY -> DomainComponent.MediaGallery(
        items.map { DomainComponent.Thumbnail(it.media.toDomain(), it.description, it.spoiler) },
    )
    DomainComponent.FILE -> file?.let { DomainComponent.File(it.toDomain(), name, size, spoiler) }
        ?: DomainComponent.Unknown(type)
    DomainComponent.SEPARATOR -> DomainComponent.Separator(divider, large = spacing == 2)
    DomainComponent.CONTAINER -> DomainComponent.Container(components.map { it.toDomain() }, accentColor, spoiler)
    else -> DomainComponent.Unknown(type)
}

private fun ApiComponentEmoji.toDomain() = DomainComponent.Emoji(id?.value, name, animated)

private fun ApiUnfurledMedia.toDomain() = DomainComponent.Media(url, proxyUrl, width, height, contentType)

val ApiMessageExtras.domainComponents: List<DomainComponent>
    get() = components.map { it.toDomain() }.filter { it !is DomainComponent.Unknown }

/** Who a bot's message answers, for the "X used /cmd" line above it */
@Immutable
data class DomainInteractionInfo(
    val userId: Long?,
    val userName: String,
    val avatarHash: String?,
    /** The command with its subcommands, or null for a component or modal */
    val command: String?,
) {
    val avatarUrl: String
        get() = if (userId != null && avatarHash != null) DiscordCdnServiceImpl.getUserAvatarUrl(userId, avatarHash)
        else DiscordCdnServiceImpl.getDefaultAvatarUrl((((userId ?: 0L) shr 22) % 6).toInt())
}

val ApiMessageExtras.domainInteraction: DomainInteractionInfo?
    get() {
        val meta = interaction ?: return null
        val user = meta.user ?: return null
        return DomainInteractionInfo(
            userId = user.id.value,
            userName = user.globalName ?: user.username,
            avatarHash = user.avatar,
            command = (meta.commandName ?: meta.name)?.takeIf { meta.type == 2 },
        )
    }
