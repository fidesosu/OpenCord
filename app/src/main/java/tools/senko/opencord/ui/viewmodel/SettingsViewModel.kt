package tools.senko.opencord.ui.viewmodel

import tools.senko.opencord.manager.AppearanceSettings
import tools.senko.opencord.manager.AppearanceManager
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.manager.AccountSwitcher
import tools.senko.opencord.manager.AppIcon
import tools.senko.opencord.manager.AppIconManager
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.store.CurrentUserStore
import tools.senko.opencord.util.Logger
import tools.senko.opencord.util.collectIn

@Stable
class SettingsViewModel(
    private val api: DiscordApiService,
    private val accountSwitcher: AccountSwitcher,
    private val logger: Logger,
    private val appIconManager: AppIconManager,
    private val appearanceManager: AppearanceManager,
    currentUserStore: CurrentUserStore,
    private val notificationPrefs: tools.senko.opencord.notifications.NotificationPrefs,
    private val context: android.content.Context,
) : ViewModel() {
    val notifications = notificationPrefs.settings

    fun setNotificationsEnabled(enabled: Boolean) {
        notificationPrefs.update { it.copy(enabled = enabled) }
        if (!enabled) setBackgroundConnection(false)
    }

    fun setBackgroundConnection(enabled: Boolean) {
        notificationPrefs.update { it.copy(background = enabled) }
        tools.senko.opencord.notifications.NotificationService.sync(context, enabled)
    }

    val appearance = appearanceManager.settings

    fun updateAppearance(transform: (AppearanceSettings) -> AppearanceSettings) =
        appearanceManager.update(transform)

    var appIcon by mutableStateOf(appIconManager.current)
        private set

    fun selectAppIcon(icon: AppIcon) {
        if (icon == appIcon) return
        appIconManager.setIcon(icon)
        appIcon = icon
    }

    var user by mutableStateOf<DomainUser?>(null)
        private set

    var isLoggingOut by mutableStateOf(false)
        private set

    fun logout() {
        if (isLoggingOut) return
        isLoggingOut = true

        viewModelScope.launch(NonCancellable) {
            try {
                api.logout()
            } catch (e: Exception) {
                // Still log out locally; the token just stays valid on Discord's side
                logger.error("Settings", "Logout request failed", e)
            }

            // Continues with another saved account, or the login screen if this was the last
            accountSwitcher.removeCurrentAccount()
        }
    }

    init {
        viewModelScope.launch {
            user = currentUserStore.getCurrentUser()
        }
        currentUserStore.observeCurrentUser().collectIn(viewModelScope) {
            user = it
        }
    }
}
