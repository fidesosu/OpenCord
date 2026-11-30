package tools.senko.opencord.domain.channel

import androidx.compose.runtime.Immutable

@Immutable
data class DomainVoiceChannel(
    override val id: Long,
    override val guildId: Long?,
    override val name: String,
    override val position: Int,
    override val parentId: Long?,
    /** A Stage channel, where only speakers talk */
    val isStage: Boolean = false,
) : DomainChannel() {
    override val sortingPriority: Short get() = 3
}
