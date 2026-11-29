package tools.senko.opencord.domain.usersettings

import androidx.compose.runtime.Immutable
import tools.senko.opencord.rest.models.user.settings.ApiCustomStatus
import kotlin.time.Instant

@Immutable
data class DomainCustomStatus(
    val text: String?,
    val expiresAt: Instant?,
    val emojiId: Long?,
    val emojiName: String?
)

fun ApiCustomStatus.toDomain(): DomainCustomStatus {
    return DomainCustomStatus(
        text = text,
        expiresAt = expiresAt?.let { Instant.parse(it) },
        emojiId = emojiId?.value,
        emojiName = emojiName,
    )
}
