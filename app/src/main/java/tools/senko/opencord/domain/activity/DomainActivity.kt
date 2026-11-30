package tools.senko.opencord.domain.activity

import androidx.compose.runtime.Immutable
import tools.senko.opencord.domain.activity.types.*
import tools.senko.opencord.domain.emoji.toDomain
import tools.senko.opencord.rest.models.activity.ApiActivity

@Immutable
interface DomainActivity {
    val name: String
    val createdAt: Long
    val type: ActivityType
}

// Discord leaves most activity fields out when they're empty (a game without rich presence
// has no state or details), so none of them may be assumed present
fun ApiActivity.toDomain(): DomainActivity {
    return when (ActivityType.fromValue(this.type)) {
        ActivityType.Game -> DomainActivityGame(
            name = name,
            createdAt = createdAt ?: 0,
            id = id,
            state = state,
            details = details,
            applicationId = applicationId?.value,
            party = party?.toDomain(),
            assets = assets?.toDomain(),
            secrets = secrets?.toDomain(),
            timestamps = timestamps?.toDomain(),
        )
        ActivityType.Streaming -> DomainActivityStreaming(
            name = name,
            createdAt = createdAt ?: 0,
            id = id,
            url = url,
            state = state,
            details = details,
            assets = assets?.toDomain(),
        )
        ActivityType.Listening -> DomainActivityListening(
            name = name,
            createdAt = createdAt ?: 0,
            id = id,
            flags = flags,
            state = state,
            details = details,
            syncId = syncId,
            party = party?.toDomain(),
            assets = assets?.toDomain(),
            metadata = metadata?.toDomain(),
            timestamps = timestamps?.toDomain(),
        )
        ActivityType.Custom -> DomainActivityCustom(
            name = name,
            createdAt = createdAt ?: 0,
            status = state,
            emoji = emoji?.toDomain(),
        )
        else -> DomainActivityUnknown(
            name = name,
            createdAt = createdAt ?: 0,
        )
    }
}
