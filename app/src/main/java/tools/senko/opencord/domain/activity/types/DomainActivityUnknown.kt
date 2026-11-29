package tools.senko.opencord.domain.activity.types

import androidx.compose.runtime.Immutable
import tools.senko.opencord.domain.activity.ActivityType
import tools.senko.opencord.domain.activity.DomainActivity

// TODO: remove this once all activity types are implemented
@Immutable
data class DomainActivityUnknown(
    override val name: String,
    override val createdAt: Long,
) : DomainActivity {
    override val type = ActivityType.Unknown
}
