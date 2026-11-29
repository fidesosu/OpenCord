package tools.senko.opencord.domain.activity.types

import androidx.compose.runtime.Immutable
import tools.senko.opencord.domain.activity.ActivityType
import tools.senko.opencord.domain.activity.DomainActivity
import tools.senko.opencord.domain.emoji.DomainEmoji

@Immutable
data class DomainActivityCustom(
    override val name: String,
    override val createdAt: Long,
    val status: String?,
    val emoji: DomainEmoji?,
) : DomainActivity {
    override val type = ActivityType.Custom
}
