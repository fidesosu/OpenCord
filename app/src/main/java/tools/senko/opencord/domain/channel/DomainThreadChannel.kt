package tools.senko.opencord.domain.channel

import androidx.compose.runtime.Immutable

/** A thread: a side conversation in a text channel, or a post in a forum ([parentId]) */
@Immutable
data class DomainThreadChannel(
    override val id: Long,
    override val guildId: Long?,
    override val name: String,
    override val parentId: Long?,
    val archived: Boolean,
    val locked: Boolean,
    val messageCount: Int?,
    val ownerId: Long?,
    val isPrivate: Boolean,
) : DomainChannel() {
    // Threads have no position; newer ones come first, see [compareTo]
    override val position: Int get() = 0
    override val sortingPriority: Short get() = 2

    override fun compareTo(other: DomainChannel): Int =
        if (other is DomainThreadChannel) other.id compareTo id else super.compareTo(other)
}
