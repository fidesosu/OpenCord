package tools.senko.opencord.domain.emoji

import androidx.compose.runtime.Immutable
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl

@Immutable
data class DomainGuildEmoji(
    val id: Long,
    val name: String?,
    val animated: Boolean,
) : DomainEmoji {
    override val identifier: DomainEmojiIdentifier
        get() = DomainEmojiIdentifier(id.hashCode())

    val url: String by lazy {
        DiscordCdnServiceImpl.getGuildEmojiUrl(id, animated)
    }

//    val isDeleted: Boolean
//        get() = name == null
}
