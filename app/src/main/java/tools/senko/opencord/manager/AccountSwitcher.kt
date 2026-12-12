package tools.senko.opencord.manager

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import tools.senko.opencord.db.database.AccountDatabase
import tools.senko.opencord.db.database.CacheDatabase
import tools.senko.opencord.db.entity.EntityAccount
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.store.ChannelStore
import tools.senko.opencord.store.GuildSettingsStore
import tools.senko.opencord.store.InteractionStore
import tools.senko.opencord.store.MessageStore
import tools.senko.opencord.store.TypingStore
import tools.senko.opencord.store.RelationshipStore
import tools.senko.opencord.store.PresenceStore
import tools.senko.opencord.store.CurrentUserStore
import tools.senko.opencord.store.MemberListStore
import tools.senko.opencord.store.PrivateChannelStore
import tools.senko.opencord.store.SessionStore
import tools.senko.opencord.store.UserSettingsStore
import tools.senko.opencord.ui.AppActivity
import tools.senko.opencord.ui.LoginActivity

/**
 * Multiple accounts: every logged-in account is kept in the account database, one of them is
 * current. Switching drops everything of the old account (connection, cookies, cache, in-memory
 * state, open channel) and starts the app again as the new one, which then loads like a normal
 * start.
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

    /**
     * Forgets the current account (after logging it out on Discord's side) and continues with
     * another saved account, or the login screen when there's none left
     */
    suspend fun removeCurrentAccount()
}

class AccountSwitcherImpl(
    private val gateway: DiscordGateway,
    private val accountManager: AccountManager,
    private val accountCookieManager: AccountCookieManager,
    private val accountDatabase: AccountDatabase,
    private val cacheDatabase: CacheDatabase,
    private val persistentDataManager: PersistentDataManager,
    private val memberListStore: MemberListStore,
    private val currentUserStore: CurrentUserStore,
    private val userSettingsStore: UserSettingsStore,
    private val sessionStore: SessionStore,
    private val channelStore: ChannelStore,
    private val privateChannelStore: PrivateChannelStore,
    private val messageStore: MessageStore,
    private val interactionStore: InteractionStore,
    private val typingStore: TypingStore,
    private val guildSettingsStore: GuildSettingsStore,
    private val relationshipStore: RelationshipStore,
    private val presenceStore: PresenceStore,
    private val activityManager: ActivityManager,
    private val notificationPrefs: tools.senko.opencord.notifications.NotificationPrefs,
) : AccountSwitcher {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Switches and token refreshes one at a time, so neither sees the other half done */
    private val mutex = Mutex()

    init {
        // Discord can hand out a new token in READY; the old one stops working. The saved
        // account is keyed by token, so it moves along with it (row first, so anything that
        // reads the new current token finds the account).
        gateway.onEvent<ReadyEvent> { event ->
            val newToken = event.data.newAuthToken ?: return@onEvent

            mutex.withLock {
                val oldToken = accountManager.currentAccountToken
                if (oldToken == null || oldToken == newToken) return@withLock

                val replaced = withContext(Dispatchers.IO) {
                    // A READY of the previous account can still be queued after a switch
                    val savedUserId = accountDatabase.accounts().getAccount(oldToken)?.userId
                    if (savedUserId != null && savedUserId != event.data.user.id.value) {
                        return@withContext false
                    }
                    accountDatabase.accounts().replaceToken(oldToken, newToken)
                    true
                }
                if (!replaced) return@withLock

                accountCookieManager.replaceToken(oldToken, newToken)
                accountManager.currentAccountToken = newToken
            }
        }
    }

    override suspend fun getAccounts(): List<EntityAccount> {
        return withContext(Dispatchers.IO) { accountDatabase.accounts().getAccounts() }
    }

    override fun switchTo(token: String) {
        scope.launch { doSwitch(token) }
    }

    private suspend fun doSwitch(token: String?) {
        mutex.withLock {
            gateway.disconnect()

            withContext(Dispatchers.IO) {
                cacheDatabase.clearAllTables()
            }

            // Cookies first: they're saved under whichever account they were loaded for
            accountCookieManager.switchAccount(token)
            accountManager.setCurrentAccount(token)

            persistentDataManager.persistentGuildId = -1L // the DM list
            persistentDataManager.setOpenChannel(0L, 0L)

            memberListStore.clear()
            currentUserStore.clear()
            userSettingsStore.clear()
            sessionStore.clear()
            channelStore.clear()
            privateChannelStore.clear()
            messageStore.clear()
            interactionStore.clear()
            typingStore.clear()
            guildSettingsStore.clear()
            relationshipStore.clear()
            presenceStore.clear()
            // The periodic check would otherwise use the previous account's user and saved point
            notificationPrefs.clearAccountState()
        }

        activityManager.startActivity(if (token != null) AppActivity::class else LoginActivity::class)
    }

    override fun addAccount() {
        // Not clearing the task: backing out of the login returns to the current account
        activityManager.startActivity(LoginActivity::class, clearOld = false)
    }

    override suspend fun removeCurrentAccount() {
        val removed = accountManager.currentAccountToken
        val next = withContext(Dispatchers.IO) {
            removed?.let { accountDatabase.accounts().deleteAccount(it) }
            accountDatabase.accounts().getAccounts().firstOrNull()?.token
        }

        doSwitch(next)
    }
}
