package tools.senko.opencord.store

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.event.relationships
import tools.senko.opencord.gateway.event.RelationshipAddEvent
import tools.senko.opencord.gateway.event.RelationshipRemoveEvent
import tools.senko.opencord.gateway.event.RelationshipUpdateEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.util.MentionNames

@Immutable
data class DomainRelationship(
    val user: DomainUser,
    val type: Type,
    val nickname: String?,
) {
    enum class Type(val value: Int) {
        Friend(1),
        Blocked(2),
        Incoming(3),
        Outgoing(4);

        companion object {
            fun of(value: Int) = entries.firstOrNull { it.value == value }
        }
    }
}

/** Friends, friend requests and blocked users */
interface RelationshipStore {
    /** user id -> relationship */
    val relationships: StateFlow<Map<Long, DomainRelationship>>

    /** Whether this session's READY came, so empty [relationships] really means none */
    val loaded: StateFlow<Boolean>

    /** Forgets the current account's friends, for switching accounts */
    fun clear()

    /** Accepts an incoming request, or sends one */
    suspend fun addFriend(userId: Long)

    /** Sends a request by username */
    suspend fun sendRequest(username: String)

    /** Removes a friend, cancels or ignores a request, or unblocks */
    suspend fun remove(userId: Long)

    suspend fun block(userId: Long)
}

class RelationshipStoreImpl(
    gateway: DiscordGateway,
    private val api: DiscordApiService,
) : RelationshipStore {
    private val _relationships = MutableStateFlow<Map<Long, DomainRelationship>>(emptyMap())
    override val relationships = _relationships.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    override val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    override fun clear() {
        _relationships.value = emptyMap()
        _loaded.value = false
    }

    override suspend fun addFriend(userId: Long) = api.putRelationship(userId, type = null)
    override suspend fun sendRequest(username: String) = api.sendFriendRequest(username)
    override suspend fun remove(userId: Long) = api.deleteRelationship(userId)
    override suspend fun block(userId: Long) = api.putRelationship(userId, type = DomainRelationship.Type.Blocked.value)

    init {
        gateway.onEvent<ReadyEvent> { event ->
            val users = event.data.users.associateBy { it.id.value }
            _relationships.value = event.data.relationships.mapNotNull { relationship ->
                val user = relationship.user ?: users[relationship.userId?.value ?: relationship.id.value]
                    ?: return@mapNotNull null
                val type = DomainRelationship.Type.of(relationship.type) ?: return@mapNotNull null
                val domainUser = user.toDomain()
                MentionNames.putUser(domainUser.id, domainUser.displayName)
                domainUser.id to DomainRelationship(domainUser, type, relationship.nickname)
            }.toMap()
            _loaded.value = true
        }

        gateway.onEvent<RelationshipAddEvent> { event ->
            val user = event.data.user?.toDomain() ?: return@onEvent
            val type = DomainRelationship.Type.of(event.data.type) ?: return@onEvent
            _relationships.update { it + (user.id to DomainRelationship(user, type, event.data.nickname)) }
        }

        gateway.onEvent<RelationshipUpdateEvent> { event ->
            val id = event.data.id.value
            val type = DomainRelationship.Type.of(event.data.type)
            _relationships.update { all ->
                val old = all[id] ?: return@update all
                all + (id to old.copy(type = type ?: old.type, nickname = event.data.nickname))
            }
        }

        gateway.onEvent<RelationshipRemoveEvent> { event ->
            _relationships.update { it - event.data.id.value }
        }
    }
}
