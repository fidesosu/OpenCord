package tools.senko.opencord.domain.activity.types

import androidx.compose.runtime.Immutable
import tools.senko.opencord.domain.activity.ActivityType
import tools.senko.opencord.domain.activity.DomainActivity
import tools.senko.opencord.domain.activity.DomainActivityAssets

@Immutable
data class DomainActivityStreaming(
    override val name: String,
    override val createdAt: Long,
    val id: String?,
    val url: String?,
    val state: String?,
    val details: String?,
    val assets: DomainActivityAssets?,
) : DomainActivity {
    override val type = ActivityType.Streaming
}
