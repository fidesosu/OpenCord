package tools.senko.opencord.domain.channel

import androidx.compose.runtime.Immutable

/** A channel type OpenCord doesn't support (e.g. a hub directory); not shown */
@Immutable
data class DomainUnknownChannel(
    override val id: Long,
    override val guildId: Long?,
    override val name: String,
    override val position: Int,
    override val parentId: Long?,
    val type: Int,
) : DomainChannel() {
    override val sortingPriority: Short get() = 4
}
