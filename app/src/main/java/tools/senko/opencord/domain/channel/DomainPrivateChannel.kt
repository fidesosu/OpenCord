package tools.senko.opencord.domain.channel

import androidx.compose.runtime.Immutable
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.rest.models.ApiChannel
import tools.senko.opencord.rest.models.user.ApiUser
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl

/** A DM (type 1) or group DM (type 3) */
@Immutable
data class DomainPrivateChannel(
    val id: Long,
    val type: Int,
    val name: String,
    val iconUrl: String?,
    val recipients: List<DomainUser>,
    val lastMessageId: Long?,
) {
    val isGroup: Boolean
        get() = type == TYPE_GROUP_DM

    /** The newest activity, for sorting: the last message, or the creation time */
    val sortKey: Long
        get() = lastMessageId ?: id

    companion object {
        const val TYPE_DM = 1
        const val TYPE_GROUP_DM = 3
    }
}

val ApiChannel.isPrivate: Boolean
    get() = type == DomainPrivateChannel.TYPE_DM || type == DomainPrivateChannel.TYPE_GROUP_DM

/** @param users users by id, to resolve [ApiChannel.recipientIds] */
fun ApiChannel.toDomainPrivate(users: Map<Long, ApiUser> = emptyMap()): DomainPrivateChannel {
    val recipients = (recipients ?: recipientIds.orEmpty().mapNotNull { users[it.value] })
        .map { it.toDomain() }

    val displayName = name.ifBlank {
        recipients.joinToString(", ") { it.displayName }.ifBlank { "Unknown" }
    }

    val iconUrl = when {
        icon != null -> DiscordCdnServiceImpl.getChannelIconUrl(id.value, icon)
        type == DomainPrivateChannel.TYPE_DM -> recipients.firstOrNull()?.avatarUrl
        else -> null
    }

    return DomainPrivateChannel(
        id = id.value,
        type = type,
        name = displayName,
        iconUrl = iconUrl,
        recipients = recipients,
        lastMessageId = lastMessageId?.value,
    )
}
