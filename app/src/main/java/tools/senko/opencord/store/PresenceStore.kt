package tools.senko.opencord.store

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import tools.senko.opencord.domain.activity.DomainActivity
import tools.senko.opencord.domain.activity.toDomain
import tools.senko.opencord.domain.usersettings.DomainUserStatus
import tools.senko.opencord.domain.usersettings.fromValue
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.ApiPresence
import tools.senko.opencord.gateway.event.PresenceUpdateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.event.presences
import tools.senko.opencord.gateway.onEvent

@Immutable
data class DomainPresence(
    /** Null when offline (or invisible, which looks the same to others) */
    val status: DomainUserStatus?,
    val activities: List<DomainActivity>,
)

/**
 * Other users' online status and activities. Discord sends them for friends and for members
 * of guilds the client is subscribed to, so users not covered are unknown (not offline).
 */
interface PresenceStore {
    /** user id -> presence, for everyone Discord has told us about */
    val presences: StateFlow<Map<Long, DomainPresence>>
}

class PresenceStoreImpl(
    gateway: DiscordGateway,
) : PresenceStore {
    private val _presences = MutableStateFlow<Map<Long, DomainPresence>>(emptyMap())
    override val presences = _presences.asStateFlow()

    private fun ApiPresence.toDomain() = DomainPresence(
        status = DomainUserStatus.fromValue(status)?.takeIf { it != DomainUserStatus.Invisible },
        activities = activities.map { it.toDomain() },
    )

    init {
        gateway.onEvent<ReadyEvent> { event ->
            _presences.value = event.data.presences.mapNotNull { presence ->
                presence.id?.let { it to presence.toDomain() }
            }.toMap()
        }

        gateway.onEvent<PresenceUpdateEvent> { event ->
            val id = event.data.id ?: return@onEvent
            _presences.update { it + (id to event.data.toDomain()) }
        }
    }
}
