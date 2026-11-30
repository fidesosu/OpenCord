package tools.senko.opencord.ui.viewmodel

import kotlinx.coroutines.NonCancellable

import tools.senko.opencord.db.entity.EntityAccount

import tools.senko.opencord.manager.AccountSwitcher

import tools.senko.opencord.manager.AccountManager

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.materiiapps.partial.Partial
import tools.senko.opencord.R
import tools.senko.opencord.domain.activity.types.DomainActivityCustom
import tools.senko.opencord.domain.activity.types.DomainActivityStreaming
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji
import tools.senko.opencord.domain.usersettings.DomainCustomStatus
import tools.senko.opencord.domain.usersettings.DomainUserSettingsPartial
import tools.senko.opencord.domain.usersettings.DomainUserStatus
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.dto.UpdatePresence
import tools.senko.opencord.rest.models.activity.toApi
import tools.senko.opencord.store.CurrentUserStore
import tools.senko.opencord.store.SessionStore
import tools.senko.opencord.store.UserSettingsStore
import tools.senko.opencord.util.collectIn
import kotlinx.coroutines.launch
import kotlin.time.Clock
import tools.senko.opencord.manager.ToastManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope

@Stable
class CurrentUserViewModel(
    private val gateway: DiscordGateway,
    private val sessionStore: SessionStore,
    private val currentUserStore: CurrentUserStore,
    private val userSettingsStore: UserSettingsStore,
    private val accountManager: AccountManager,
    private val accountSwitcher: AccountSwitcher,
    private val toasts: ToastManager,
) : ViewModel() {

    /** Status changes go through REST and the gateway; failing shouldn't take the app down */
    private fun launchStatusUpdate(block: suspend CoroutineScope.() -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                toasts.showToast(R.string.status_error_update)
            }
        }
    }
    sealed interface State {
        object Loading : State
        object Loaded : State
        object Error : State
    }

    var state by mutableStateOf<State>(State.Loading)
        private set

    var avatarUrl by mutableStateOf("")
        private set
    var username by mutableStateOf("")
        private set
    var discriminator by mutableStateOf("")
        private set

    var userStatus by mutableStateOf<DomainUserStatus?>(null)
        private set
    var userCustomStatus by mutableStateOf<DomainCustomStatus?>(null)
        private set
    var isStreaming by mutableStateOf(false)
        private set

    /** The accounts that can be switched to (the current one included) */
    var accounts by mutableStateOf<List<EntityAccount>>(emptyList())
        private set

    val currentToken: String?
        get() = accountManager.currentAccountToken

    fun loadAccounts() {
        viewModelScope.launch {
            accounts = accountSwitcher.getAccounts()
        }
    }

    fun switchAccount(token: String) {
        if (token == currentToken) return
        accountSwitcher.switchTo(token)
    }

    fun addAccount() {
        accountSwitcher.addAccount()
    }

    fun setStatus(status: DomainUserStatus) {
        userStatus = status
        launchStatusUpdate {

            gateway.updatePresence(
                UpdatePresence(
                    status = status.value,
                    afk = null,
                    since = Clock.System.now().toEpochMilliseconds(),
                    activities = sessionStore.getActivities()?.mapNotNull { it.toApi() } ?: return@launchStatusUpdate,
                ),
            )

            userSettingsStore.updateUserSettings(
                DomainUserSettingsPartial(
                    status = Partial.Value(status),
                ),
            )
        }
    }

    fun setCustomStatus(status: DomainCustomStatus?) {
        launchStatusUpdate {
            val currentStatus = sessionStore.getCurrentSession()?.status
                ?: return@launchStatusUpdate
            val currentActivities = sessionStore.getActivities()
                ?.filter { it !is DomainActivityCustom }
                ?.toMutableList()
                ?: return@launchStatusUpdate

            userSettingsStore.updateUserSettings(
                DomainUserSettingsPartial(
                    customStatus = Partial.Value(status),
                ),
            )

            val currentMillis = Clock.System.now().toEpochMilliseconds()

            if (status != null) {
                currentActivities += DomainActivityCustom(
                    name = "Custom Status",
                    status = status.text,
                    createdAt = currentMillis,
                    emoji = when {
                        status.emojiId != null && status.emojiName != null -> DomainGuildEmoji(
                            id = status.emojiId,
                            name = status.emojiName,
                            animated = false, // TODO: where can i get this from
                        )
                        status.emojiName != null -> DomainUnicodeEmoji(
                            emoji = status.emojiName,
                        )
                        else -> null
                    },
                )
            }

            gateway.updatePresence(
                UpdatePresence(
                    status = currentStatus,
                    since = currentMillis,
                    afk = null,
                    activities = currentActivities.mapNotNull { it.toApi() },
                ),
            )
        }
    }

    init {
        currentUserStore.observeCurrentUser().collectIn(viewModelScope) { user ->
            avatarUrl = user.avatarUrl
            username = user.displayName
            discriminator = user.formattedDiscriminator
            state = State.Loaded
        }

        userSettingsStore.observeUserSettings().collectIn(viewModelScope) { event ->
            userStatus = event.status
            userCustomStatus = event.customStatus
        }

        sessionStore.observeActivities().collectIn(viewModelScope) { event ->
            isStreaming = event.any { it is DomainActivityStreaming }
        }
    }
}
