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
import tools.senko.opencord.manager.ClipboardManager
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.rest.models.user.ApiUserProfile
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl
import tools.senko.opencord.store.ChatNavigator
import tools.senko.opencord.store.CurrentUserStore
import tools.senko.opencord.store.DomainPresence
import tools.senko.opencord.store.DomainRelationship
import tools.senko.opencord.store.GuildStore
import tools.senko.opencord.store.PresenceStore
import tools.senko.opencord.store.RelationshipStore
import tools.senko.opencord.store.RoleStore
import tools.senko.opencord.util.MentionNames
import tools.senko.opencord.util.collectIn
import kotlinx.coroutines.flow.firstOrNull

/** A user's profile, as shown when tapping their name or avatar */
@Stable
class UserProfileViewModel(
    private val userId: Long,
    /** The guild the profile was opened in, for nickname, roles and join date */
    private val guildId: Long?,
    private val api: DiscordApiService,
    private val roles: RoleStore,
    private val guilds: GuildStore,
    private val relationships: RelationshipStore,
    presences: PresenceStore,
    private val currentUser: CurrentUserStore,
    private val navigator: ChatNavigator,
    private val clipboard: ClipboardManager,
    private val toasts: ToastManager,
) : ViewModel() {
    sealed interface State {
        object Loading : State
        class Loaded(val profile: ApiUserProfile) : State
        object Error : State
    }

    data class Role(val name: String, /** RGB, 0 for none */ val color: Int)

    var state by mutableStateOf<State>(State.Loading)
        private set

    var presence by mutableStateOf<DomainPresence?>(null)
        private set
    var relationship by mutableStateOf<DomainRelationship.Type?>(null)
        private set
    var isSelf by mutableStateOf(false)
        private set

    /** The user's roles in [guildId], highest first */
    var memberRoles by mutableStateOf<List<Role>>(emptyList())
        private set
    data class MutualGuild(val id: Long, val name: String, val iconUrl: String?)

    var mutualGuilds by mutableStateOf<List<MutualGuild>>(emptyList())
        private set

    /** Set once a DM was opened; the sheet closes and the app goes to the chat */
    /** Went somewhere else (a DM, a server), so the sheet closes */
    var navigatedAway by mutableStateOf(false)
        private set

    val bannerUrl: String?
        get() {
            val profile = (state as? State.Loaded)?.profile ?: return null
            val banner = profile.guildMemberProfile?.banner ?: profile.profile?.banner ?: return null
            return DiscordCdnServiceImpl.getUserBannerUrl(userId, banner)
        }

    fun load() {
        state = State.Loading
        viewModelScope.launch {
            try {
                val profile = api.getUserProfile(userId, guildId)
                val guildRoles = guildId?.let { roles.getRoles(it) }.orEmpty()
                memberRoles = profile.guildMember?.roles.orEmpty()
                    .mapNotNull { guildRoles[it.value] }
                    .sortedByDescending { it.position }
                    .map { Role(it.name, it.color) }
                mutualGuilds = profile.mutualGuilds.orEmpty().mapNotNull { mutual ->
                    guilds.fetchGuild(mutual.id.value)?.let { MutualGuild(it.id, it.name, it.iconUrl) }
                }
                state = State.Loaded(profile)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                state = State.Error
            }
        }
    }

    fun sendMessage() {
        viewModelScope.launch {
            try {
                val dm = api.openDm(userId)
                navigator.open(ChatNavigator.DIRECT_MESSAGES, dm.id.value)
                navigatedAway = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toasts.showToast(R.string.profile_error)
            }
        }
    }

    fun openGuild(guildId: Long) {
        navigator.showGuild(guildId)
        navigatedAway = true
    }

    fun addFriend() = relationshipAction(R.string.profile_request_sent) { relationships.addFriend(userId) }
    fun removeFriend() = relationshipAction(null) { relationships.remove(userId) }
    fun block() = relationshipAction(R.string.profile_blocked) { relationships.block(userId) }

    private fun relationshipAction(done: Int?, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                done?.let { toasts.showToast(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toasts.showToast(R.string.profile_error)
            }
        }
    }

    fun copyId() {
        clipboard.setText(userId.toString())
        toasts.showToast(R.string.message_toast_copied_id)
    }

    init {
        load()
        presences.presences.collectIn(viewModelScope) { presence = it[userId] }
        relationships.relationships.collectIn(viewModelScope) { relationship = it[userId]?.type }
        viewModelScope.launch {
            isSelf = currentUser.observeCurrentUser().firstOrNull()?.id == userId
        }
    }
}

/** Shown for mentions of this user while their profile is around */
internal fun rememberName(id: Long, name: String) = MentionNames.putUser(id, name)
