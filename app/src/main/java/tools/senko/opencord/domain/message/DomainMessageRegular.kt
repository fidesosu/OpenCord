package tools.senko.opencord.domain.message

import tools.senko.opencord.rest.models.message.ApiMessageExtras
import tools.senko.opencord.rest.models.message.ApiMessageFlags
import androidx.compose.runtime.Immutable
import com.github.materiiapps.partial.Partialize
import tools.senko.opencord.domain.attachment.DomainAttachment
import tools.senko.opencord.domain.embed.DomainEmbed
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.util.SimpleAstParser
import tools.senko.opencord.util.Timestamp
import tools.senko.opencord.util.MessageRenderContext
import tools.senko.simpleast.render
import kotlinx.collections.immutable.ImmutableList
import kotlin.time.Instant
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

@Immutable
@Partialize
data class DomainMessageRegular(
    override val id: Long,
    override val channelId: Long,
    override val guildId: Long?,
    override val timestamp: Instant,
    override val pinned: Boolean,
    override val content: String,
    override val author: DomainUser,
    val editedTimestamp: Instant?,
    val attachments: ImmutableList<DomainAttachment>,
    val embeds: ImmutableList<DomainEmbed>,
    val isReply: Boolean,
    val referencedMessage: DomainMessage?,
    val mentionEveryone: Boolean,
    val mentions: List<DomainUser>,
    /** Ids of the roles mentioned with <@&id> */
    val mentionRoles: List<Long> = emptyList(),
    /** A forward, stickers, a poll or components, when the message has them */
    val extras: ApiMessageExtras? = null,
) : DomainMessage, KoinComponent {
    override val contentRendered by lazy {
        render(
            nodes = get<SimpleAstParser>()
                .parse(content, null),
            renderContext = MessageRenderContext(mentions.associate { it.id to it.displayName }),
        ).toAnnotatedString()
    }
    override val formattedTimestamp by lazy {
        Timestamp.getFormattedTimestamp(timestamp)
    }
    override val isDeletable get() = true

    val forward: DomainForward? by lazy { extras?.forward }
    val stickers: List<DomainSticker> by lazy { extras?.domainStickers.orEmpty() }
    val poll: DomainPoll? by lazy { extras?.domainPoll }
    val components: List<DomainComponent> by lazy { extras?.domainComponents.orEmpty() }
    val interaction: DomainInteractionInfo? by lazy { extras?.domainInteraction }

    /** A bot's answer only this user can see; it isn't stored by Discord */
    val isEphemeral: Boolean get() = extras?.hasFlag(ApiMessageFlags.EPHEMERAL) == true

    /** A bot's deferred answer that it's still working on */
    val isLoading: Boolean get() = extras?.hasFlag(ApiMessageFlags.LOADING) == true

    /** The bot to send interactions with this message's components to */
    val applicationId: Long? get() = extras?.applicationId?.value ?: author.id.takeIf { author.bot }

    /** Rendered like the message's own text, for a forward */
    val forwardRendered by lazy {
        forward?.let {
            render(
                nodes = get<SimpleAstParser>().parse(it.content, null),
                renderContext = MessageRenderContext(emptyMap()),
            ).toAnnotatedString()
        }
    }

    val isEdited: Boolean
        get() = editedTimestamp != null

    // Collapse twitter embeds into a single visible embed with multiple images
    /**
     * The message is nothing but a link to media that Discord embedded (a picture or GIF),
     * so the link itself doesn't need to be shown, like in the official client
     */
    val isOnlyMediaLink by lazy {
        val link = content.trim().removeSurrounding("<", ">")
        link.isNotEmpty() && !link.contains(' ') &&
            embeds.any { it.isMediaOnly && it.url == link }
    }

    val isTwitterMultiImageMessage by lazy {
        embeds.isNotEmpty()
                && embeds.first().url?.startsWith("https://twitter.com/") ?: false
                && embeds.all { it.image != null && it.url == embeds.first().url }
    }
}
