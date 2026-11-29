package tools.senko.opencord.domain.activity

import androidx.compose.runtime.Immutable
import tools.senko.opencord.rest.models.activity.ApiActivityTimestamp
import kotlin.time.Instant

@Immutable
data class DomainActivityTimestamp(
    val start: Instant?,
    val end: Instant?,
)

fun ApiActivityTimestamp.toDomain(): DomainActivityTimestamp {
    return DomainActivityTimestamp(
        start = start?.let { Instant.fromEpochMilliseconds(it.toLong()) },
        end = end?.let { Instant.fromEpochMilliseconds(it.toLong()) },
    )
}
