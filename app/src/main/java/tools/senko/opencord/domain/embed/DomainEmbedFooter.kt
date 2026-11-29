package tools.senko.opencord.domain.embed

import androidx.compose.runtime.Immutable
import tools.senko.opencord.rest.models.embed.ApiEmbedFooter
import tools.senko.opencord.util.Timestamp
import kotlin.time.Instant

@Immutable
data class DomainEmbedFooter(
    val text: String,
    val timestamp: Instant?,
    val iconUrl: String?,
    val proxyIconUrl: String?,
) {
    val formattedTimestamp: String? by lazy {
        timestamp?.let { Timestamp.getFormattedTimestamp(it) }
    }

    val displayUrl: String? by lazy {
        if (proxyIconUrl != null) {
            "$proxyIconUrl?width=64&height=64"
        } else {
            iconUrl
        }
    }
}

fun ApiEmbedFooter.toDomain(timestamp: Instant?): DomainEmbedFooter {
    return DomainEmbedFooter(
        text = text,
        timestamp = timestamp,
        iconUrl = iconUrl,
        proxyIconUrl = proxyIconUrl,
    )
}
