package tools.senko.opencord.ui.viewmodel

import tools.senko.opencord.manager.AppearanceSettings
import tools.senko.opencord.manager.AppearanceManager
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tools.senko.opencord.db.database.AccountDatabase
import tools.senko.opencord.db.database.CacheDatabase
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.manager.AccountManager
import tools.senko.opencord.manager.ActivityManager
import tools.senko.opencord.manager.AppIcon
import tools.senko.opencord.manager.AppIconManager
import tools.senko.opencord.manager.PersistentDataManager
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.store.CurrentUserStore
import tools.senko.opencord.ui.LoginActivity
import tools.senko.opencord.util.Logger
import tools.senko.opencord.util.collectIn

@Stable
class SettingsViewModel(
    private val api: DiscordApiService,
    private val gateway: DiscordGateway,
    private val accountManager: AccountManager,
    private val accountDatabase: AccountDatabase,
    private val cacheDatabase: CacheDatabase,
    private val persistentDataManager: PersistentDataManager,
    private val activityManager: ActivityManager,
    private val logger: Logger,
    private val appIconManager: AppIconManager,
    private val appearanceManager: AppearanceManager,
    currentUserStore: CurrentUserStore,
) : ViewModel() {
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
            val token = accountManager.currentAccountToken

            try {
                api.logout()
            } catch (e: Exception) {
                // Still log out locally; the token just stays valid on Discord's side
                logger.error("Settings", "Logout request failed", e)
            }

            gateway.disconnect()

            withContext(Dispatchers.IO) {
                token?.let { accountDatabase.accounts().deleteAccount(it) }
                cacheDatabase.clearAllTables()
            }

            accountManager.currentAccountToken = null
            persistentDataManager.persistentGuildId = -1L // the DM list
            persistentDataManager.setOpenChannel(0L, 0L)

            activityManager.startActivity(LoginActivity::class)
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
