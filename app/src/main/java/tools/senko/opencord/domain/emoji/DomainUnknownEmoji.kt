package tools.senko.opencord.domain.emoji

import kotlinx.serialization.Serializable

@Serializable
object DomainUnknownEmoji : DomainEmoji {
    override val identifier: DomainEmojiIdentifier
        get() = DomainEmojiIdentifier(null)
}
