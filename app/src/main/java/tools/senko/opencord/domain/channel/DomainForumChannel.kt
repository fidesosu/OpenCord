package tools.senko.opencord.domain.channel

import androidx.compose.runtime.Immutable

/** A forum (or media) channel: a list of posts, each of which is a thread */
@Immutable
data class DomainForumChannel(
    override val id: Long,
    override val guildId: Long?,
    override val name: String,
    override val position: Int,
    override val parentId: Long?,
    val nsfw: Boolean,
    val topic: String?,
    val isMedia: Boolean,
) : DomainChannel() {
    override val sortingPriority: Short get() = 2
}
