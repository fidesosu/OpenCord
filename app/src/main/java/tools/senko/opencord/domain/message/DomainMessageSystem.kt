package tools.senko.opencord.domain.message

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.buildAnnotatedString
import com.github.materiiapps.partial.Partialize
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.rest.models.message.ApiMessageType
import tools.senko.opencord.util.Timestamp
import kotlin.time.Instant

/**
 * A notice Discord posts in a channel (pins, calls, boosts, renames...), shown as one line.
 * What it says depends on [kind]; [content] holds the detail some kinds have, like the new
 * channel name or the boost count.
 */
@Immutable
@Partialize
data class DomainMessageSystem(
    override val id: Long,
    override val channelId: Long,
    override val guildId: Long?,
    override val timestamp: Instant,
    override val pinned: Boolean,
    override val content: String,
    override val author: DomainUser,
    val kind: ApiMessageType,
    /** The user added or removed for group DM recipient changes */
    val mentions: List<DomainUser>,
) : DomainMessage {
    override val contentRendered get() = buildAnnotatedString { append(content) }
    override val formattedTimestamp by lazy {
        Timestamp.getFormattedTimestamp(timestamp)
    }
    override val isDeletable get() = kind != ApiMessageType.RecipientAdd && kind != ApiMessageType.RecipientRemove
}
