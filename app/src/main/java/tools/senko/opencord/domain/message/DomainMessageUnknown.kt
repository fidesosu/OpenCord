package tools.senko.opencord.domain.message

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.buildAnnotatedString
import com.github.materiiapps.partial.Partialize
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.util.Timestamp
import kotlin.time.Instant

@Immutable
@Partialize
data class DomainMessageUnknown(
    override val id: Long,
    override val channelId: Long,
    override val guildId: Long?,
    override val timestamp: Instant,
    override val pinned: Boolean,
    override val content: String,
    override val author: DomainUser
) : DomainMessage {
    override val contentRendered get() = buildAnnotatedString {}
    override val formattedTimestamp by lazy {
        Timestamp.getFormattedTimestamp(timestamp)
    }
    override val isDeletable get() = true
}
