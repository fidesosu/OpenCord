package tools.senko.opencord.ui.viewmodel

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import tools.senko.opencord.R
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.store.ChatNavigator
import tools.senko.opencord.store.DomainPresence
import tools.senko.opencord.store.DomainRelationship
import tools.senko.opencord.store.PresenceStore
import tools.senko.opencord.store.RelationshipStore
import tools.senko.opencord.util.collectIn

@Stable
class FriendsViewModel(
    private val relationshipStore: RelationshipStore,
    presenceStore: PresenceStore,
    private val api: DiscordApiService,
    private val navigator: ChatNavigator,
    private val toasts: ToastManager,
) : ViewModel() {
    enum class Tab { Online, All, Pending, Blocked }

    var tab by mutableStateOf(Tab.Online)

    private var relationships by mutableStateOf<Map<Long, DomainRelationship>>(emptyMap())
    var presences by mutableStateOf<Map<Long, DomainPresence>>(emptyMap())
        private set

    /** False until the gateway sent the friends list */
    var loaded by mutableStateOf(relationshipStore.loaded.value)
        private set

    val shown: List<DomainRelationship>
        get() {
            val all = relationships.values
            val list = when (tab) {
                Tab.Online -> all.filter { it.type == DomainRelationship.Type.Friend && presences[it.user.id]?.status != null }
                Tab.All -> all.filter { it.type == DomainRelationship.Type.Friend }
                Tab.Pending -> all.filter {
                    it.type == DomainRelationship.Type.Incoming || it.type == DomainRelationship.Type.Outgoing
                }
                Tab.Blocked -> all.filter { it.type == DomainRelationship.Type.Blocked }
            }
            return list.sortedBy { (it.nickname ?: it.user.displayName).lowercase() }
        }

    val pendingCount: Int
        get() = relationships.values.count { it.type == DomainRelationship.Type.Incoming }

    /** Set when a DM was opened; the screen goes back to the chat */
    var openedDm by mutableStateOf(false)
        private set

    fun accept(userId: Long) = action { relationshipStore.addFriend(userId) }
    fun remove(userId: Long) = action { relationshipStore.remove(userId) }

    fun sendRequest(username: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                relationshipStore.sendRequest(username.trim().removePrefix("@"))
                toasts.showToast(R.string.profile_request_sent)
                onDone(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toasts.showToast(R.string.friends_add_failed)
                onDone(false)
            }
        }
    }

    fun message(userId: Long) {
        viewModelScope.launch {
            try {
                val dm = api.openDm(userId)
                navigator.open(ChatNavigator.DIRECT_MESSAGES, dm.id.value)
                openedDm = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toasts.showToast(R.string.profile_error)
            }
        }
    }

    private fun action(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toasts.showToast(R.string.profile_error)
            }
        }
    }

    init {
        relationshipStore.loaded.collectIn(viewModelScope) { loaded = it }
        relationshipStore.relationships.collectIn(viewModelScope) { relationships = it }
        presenceStore.presences.collectIn(viewModelScope) { presences = it }
    }
}
