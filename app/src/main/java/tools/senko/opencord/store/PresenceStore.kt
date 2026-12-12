package tools.senko.opencord.store

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentHashMapOf
import kotlinx.collections.immutable.toPersistentHashMap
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

    /** Forgets everyone's presence, for switching accounts */
    fun clear()
}

class PresenceStoreImpl(
    gateway: DiscordGateway,
) : PresenceStore {
    // Persistent, so each update shares the map instead of copying everyone's presence
    private val _presences = MutableStateFlow<PersistentMap<Long, DomainPresence>>(persistentHashMapOf())
    override val presences: StateFlow<Map<Long, DomainPresence>> = _presences.asStateFlow()

    override fun clear() {
        _presences.value = persistentHashMapOf()
    }

    private fun ApiPresence.toDomain() = DomainPresence(
        status = DomainUserStatus.fromValue(status)?.takeIf { it != DomainUserStatus.Invisible },
        activities = activities.map { it.toDomain() },
    )

    init {
        gateway.onEvent<ReadyEvent> { event ->
            _presences.value = event.data.presences.mapNotNull { presence ->
                presence.id?.let { it to presence.toDomain() }
            }.toMap().toPersistentHashMap()
        }

        gateway.onEvent<PresenceUpdateEvent> { event ->
            val id = event.data.id ?: return@onEvent
            val presence = event.data.toDomain()
            // Unchanged presences (Discord repeats them) don't wake every observer
            _presences.update { if (it[id] == presence) it else it.put(id, presence) }
        }
    }
}
