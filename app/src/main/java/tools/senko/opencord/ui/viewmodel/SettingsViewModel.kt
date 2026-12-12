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
import tools.senko.opencord.notifications.BackgroundMode
import tools.senko.opencord.notifications.BackgroundNotifications
import tools.senko.opencord.notifications.NotificationLevel
import tools.senko.opencord.notifications.NotificationSettings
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

    fun setNotificationsEnabled(enabled: Boolean) = updateNotifications { it.copy(enabled = enabled) }

    fun setBackgroundMode(mode: BackgroundMode) = updateNotifications { it.copy(background = mode) }

    fun setNotificationLevel(level: NotificationLevel) = updateNotifications { it.copy(level = level) }

    private fun updateNotifications(transform: (NotificationSettings) -> NotificationSettings) {
        notificationPrefs.update(transform)
        BackgroundNotifications.apply(context, notificationPrefs.settings.value)
        refreshBatteryRestricted()
    }

    /** The system may stop background notifications (shown as a warning while they're on) */
    var batteryRestricted by mutableStateOf(BackgroundNotifications.isBatteryRestricted(context))
        private set

    /** Checked again when the screen comes back, as the user may have changed it in the system settings */
    fun refreshBatteryRestricted() {
        batteryRestricted = BackgroundNotifications.isBatteryRestricted(context)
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
