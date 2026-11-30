package tools.senko.opencord.manager

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tools.senko.opencord.db.database.AccountDatabase
import tools.senko.opencord.db.database.CacheDatabase
import tools.senko.opencord.db.entity.EntityAccount
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.store.MemberListStore
import tools.senko.opencord.ui.AppActivity
import tools.senko.opencord.ui.LoginActivity

/**
 * Multiple accounts: every logged-in account is kept in the account database, one of them is
 * current. Switching drops everything of the old account (connection, cache, open channel) and
 * starts the app again as the new one, which then loads like a normal start.
 */
interface AccountSwitcher {
    suspend fun getAccounts(): List<EntityAccount>

    /**
     * Makes [token]'s account the current one and restarts the app's screens with it. Runs in
     * its own scope: the screens that ask for it are gone before it's done.
     */
    fun switchTo(token: String)

    /** Opens the login screen to add another account, keeping the current one until it succeeds */
    fun addAccount()
}

class AccountSwitcherImpl(
    private val gateway: DiscordGateway,
    private val accountManager: AccountManager,
    private val accountDatabase: AccountDatabase,
    private val cacheDatabase: CacheDatabase,
    private val persistentDataManager: PersistentDataManager,
    private val memberListStore: MemberListStore,
    private val activityManager: ActivityManager,
) : AccountSwitcher {
    override suspend fun getAccounts(): List<EntityAccount> {
        return withContext(Dispatchers.IO) { accountDatabase.accounts().getAccounts() }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun switchTo(token: String) {
        scope.launch { doSwitch(token) }
    }

    private suspend fun doSwitch(token: String) {
        gateway.disconnect()

        withContext(Dispatchers.IO) {
            cacheDatabase.clearAllTables()
        }

        accountManager.currentAccountToken = token
        persistentDataManager.persistentGuildId = -1L // the DM list
        persistentDataManager.setOpenChannel(0L, 0L)
        memberListStore.clear()

        activityManager.startActivity(AppActivity::class)
    }

    override fun addAccount() {
        // Not clearing the task: backing out of the login returns to the current account
        activityManager.startActivity(LoginActivity::class, clearOld = false)
    }
}
