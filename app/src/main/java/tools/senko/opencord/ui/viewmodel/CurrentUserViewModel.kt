package tools.senko.opencord.ui.viewmodel

import kotlinx.coroutines.NonCancellable

import tools.senko.opencord.rest.models.user.ApiProfileBadge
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.rest.service.DiscordCdnServiceImpl

@Stable
class CurrentUserViewModel(
    private val gateway: DiscordGateway,
    private val sessionStore: SessionStore,
    private val currentUserStore: CurrentUserStore,
    private val userSettingsStore: UserSettingsStore,
    private val accountManager: AccountManager,
    private val accountSwitcher: AccountSwitcher,
    private val api: DiscordApiService,
    private val toasts: ToastManager,
) : ViewModel() {

    /** Status changes go through REST and the gateway; failing shouldn't take the app down */
    private fun launchStatusUpdate(onFailure: () -> Unit = {}, block: suspend CoroutineScope.() -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                onFailure()
                toasts.showToast(R.string.status_error_update)
            }
        }
    }

    sealed interface State {
        object Loading : State
        object Loaded : State

        /** Discord refused the connection, so the account won't load (see [DiscordGateway.State.Rejected]) */
        object Error : State
    }

    var state by mutableStateOf<State>(State.Loading)
        private set

    var userId by mutableStateOf(0L)
        private set
    var avatarUrl by mutableStateOf("")
        private set
    var username by mutableStateOf("")
        private set
    var discriminator by mutableStateOf("")
        private set

    var userStatus by mutableStateOf<DomainUserStatus?>(null)
        private set

    /** The custom status, or null once it has expired */
    var userCustomStatus by mutableStateOf<DomainCustomStatus?>(null)
        private set
    var isStreaming by mutableStateOf(false)
        private set

    // From the profile, loaded when the sheet opens
    var bannerUrl by mutableStateOf<String?>(null)
        private set

    /** RGB */
    var accentColor by mutableStateOf<Int?>(null)
        private set
    var pronouns by mutableStateOf<String?>(null)
        private set

    var badges by mutableStateOf<List<ApiProfileBadge>>(emptyList())
        private set

    /** The accounts that can be switched to (the current one included) */
    var accounts by mutableStateOf<List<EntityAccount>>(emptyList())
        private set

    val currentToken: String?
        get() = accountManager.currentAccountToken

    /** The emoji of the custom status, to show beside its text */
    val customStatusEmoji: DomainEmoji?
        get() = userCustomStatus?.emoji()

    /** Loads what the sheet shows beyond the bottom bar: the accounts and the profile */
    fun loadSheet() {
        viewModelScope.launch {
            accounts = accountSwitcher.getAccounts()
        }
        loadProfile()
    }

    private var profileJob: Job? = null

    private fun loadProfile() {
        val id = userId.takeIf { it != 0L } ?: return
        if (profileJob?.isActive == true) return

        profileJob = viewModelScope.launch {
            try {
                val response = api.getUserProfile(id, null)
                val profile = response.profile
                badges = response.badges
                bannerUrl = profile?.banner?.let { DiscordCdnServiceImpl.getUserBannerUrl(id, it) }
                accentColor = profile?.accentColor
                pronouns = profile?.pronouns?.takeIf { it.isNotBlank() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The header falls back to the accent color; not worth interrupting for
                e.printStackTrace()
            }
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
        val previous = userStatus
        if (status == previous) return
        userStatus = status

        launchStatusUpdate(onFailure = { userStatus = previous }) {
            // The settings are what Discord keeps; the presence is what others see right now
            userSettingsStore.updateUserSettings(
                DomainUserSettingsPartial(
                    status = Partial.Value(status),
                ),
            )

            gateway.updatePresence(
                UpdatePresence(
                    status = status.value,
                    afk = null,
                    since = Clock.System.now().toEpochMilliseconds(),
                    activities = sessionStore.getActivities().orEmpty().mapNotNull { it.toApi() },
                ),
            )
        }
    }

    fun setCustomStatus(status: DomainCustomStatus?) {
        val previous = userCustomStatus
        userCustomStatus = status

        launchStatusUpdate(onFailure = { userCustomStatus = previous }) {
            userSettingsStore.updateUserSettings(
                DomainUserSettingsPartial(
                    customStatus = Partial.Value(status),
                ),
            )

            val currentMillis = Clock.System.now().toEpochMilliseconds()
            val activities = sessionStore.getActivities().orEmpty()
                .filter { it !is DomainActivityCustom }
                .toMutableList()

            if (status != null) {
                activities += DomainActivityCustom(
                    name = "Custom Status",
                    status = status.text,
                    createdAt = currentMillis,
                    emoji = status.emoji(),
                )
            }

            gateway.updatePresence(
                UpdatePresence(
                    status = (userStatus ?: DomainUserStatus.Online).value,
                    since = currentMillis,
                    afk = null,
                    activities = activities.mapNotNull { it.toApi() },
                ),
            )
        }
    }

    private var expiryJob: Job? = null

    /** Shows [status] until it expires; Discord doesn't always say when that happens */
    private fun showCustomStatus(status: DomainCustomStatus?) {
        expiryJob?.cancel()
        val expiresAt = status?.expiresAt
        if (expiresAt != null && expiresAt <= Clock.System.now()) {
            userCustomStatus = null
            return
        }
        userCustomStatus = status
        if (expiresAt != null) {
            expiryJob = viewModelScope.launch {
                delay(expiresAt - Clock.System.now())
                userCustomStatus = null
            }
        }
    }

    init {
        currentUserStore.observeCurrentUser().collectIn(viewModelScope) { user ->
            val changed = user.id != userId
            userId = user.id
            avatarUrl = user.avatarUrl
            username = user.displayName
            discriminator = user.formattedDiscriminator
            state = State.Loaded
            // The banner and accent may have changed with the profile
            if (changed) {
                bannerUrl = null
                accentColor = null
                pronouns = null
            }
        }

        userSettingsStore.observeUserSettings().collectIn(viewModelScope) { event ->
            userStatus = event.status
            showCustomStatus(event.customStatus)
        }

        sessionStore.observeActivities().collectIn(viewModelScope) { event ->
            isStreaming = event.any { it is DomainActivityStreaming }
        }

        gateway.state.collectIn(viewModelScope) { gatewayState ->
            if (gatewayState is DiscordGateway.State.Rejected && state == State.Loading) {
                state = State.Error
            }
        }
    }
}

/** The emoji a custom status shows, if it has one */
fun DomainCustomStatus.emoji(): DomainEmoji? = when {
    emojiId != null -> DomainGuildEmoji(
        id = emojiId,
        name = emojiName,
        animated = false, // Discord doesn't say in the custom status
    )
    emojiName != null -> DomainUnicodeEmoji(emoji = emojiName)
    else -> null
}
