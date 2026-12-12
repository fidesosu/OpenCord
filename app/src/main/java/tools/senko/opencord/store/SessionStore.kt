package tools.senko.opencord.store

import tools.senko.opencord.domain.activity.DomainActivity
import tools.senko.opencord.domain.activity.toDomain
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.dto.SessionData
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.event.SessionsReplaceEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.rest.models.activity.ApiActivity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.map

// TODO: proper session domain models in refactor
interface SessionStore {
    fun observeSessions(): Flow<List<SessionData>>
    fun observeCurrentSession(): Flow<SessionData>
    fun observeActivities(): Flow<List<DomainActivity>>

    fun getActivities(): List<DomainActivity>?
    fun getCurrentSession(): SessionData?

    /** This connection's gateway session, which interactions are sent with */
    val sessionId: String?

    /** Forgets the current account's data, for switching accounts */
    fun clear()
}

class SessionStoreImpl(
    gateway: DiscordGateway,
) : SessionStore {
    private val events = MutableSharedFlow<List<SessionData>>(replay = 1)
    private val activityEvents = MutableSharedFlow<List<DomainActivity>>()

    private var _sessionId: String? = null
    private var _currentSession: SessionData? = null
    private var _activities: List<DomainActivity>? = null

    override fun observeSessions() = events

    override fun observeCurrentSession(): Flow<SessionData> {
        return events.map { event ->
            event.find { it.sessionId == _sessionId }
                ?: throw IllegalStateException("Active session not found in sessions list")
        }
    }

    override fun observeActivities() = activityEvents
    override fun getActivities() = _activities
    override fun getCurrentSession() = _currentSession
    override val sessionId: String? get() = _sessionId

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun clear() {
        _sessionId = null
        _currentSession = null
        _activities = null
        events.resetReplayCache()
    }

    private suspend fun handleSessionsUpdate(sessions: List<SessionData>) {
        val newSessions = sessions
            .filter { it.sessionId != "all" }
            .also { events.emit(it) }

        newSessions
            .flatMap { it.activities }
            .map(ApiActivity::toDomain)
            .also { _activities = it }
            .also { activityEvents.emit(it) }

        _currentSession = newSessions
            .find { it.sessionId == _sessionId }
    }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            _sessionId = event.data.sessionId
            handleSessionsUpdate(event.data.sessions)
        }

        gateway.onEvent<SessionsReplaceEvent> {
            handleSessionsUpdate(it.data)
        }
    }
}
