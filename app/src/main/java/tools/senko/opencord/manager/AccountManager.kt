package tools.senko.opencord.manager

import android.content.SharedPreferences
import tools.senko.opencord.db.database.AccountDatabase
import tools.senko.opencord.manager.base.BasePreferenceManager
import tools.senko.opencord.util.DiscordLocale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

interface AccountManager {
    var currentAccountToken: String?
    var locale: String?
    val isLoggedIn: Boolean

    /** Makes [token]'s account current (null: logged out) and loads that account's locale */
    suspend fun setCurrentAccount(token: String?)
}

// TODO: refactor this completely
class AccountManagerImpl(
    authPrefs: SharedPreferences,
    private val accounts: AccountDatabase,
) : BasePreferenceManager(authPrefs), AccountManager {
    private val scope = CoroutineScope(Dispatchers.IO)

    override var currentAccountToken: String?
        get() = getString(USER_TOKEN_KEY, null)
        set(value) {
            putString(USER_TOKEN_KEY, value)
        }

    private var _locale: String? = null
    override var locale: String?
        get() = _locale
        set(value) {
            _locale = value
            scope.launch {
                currentAccountToken?.let { token ->
                    accounts.accounts().setLocale(token, value)
                }
            }
        }

    override val isLoggedIn: Boolean
        get() = currentAccountToken != null

    override suspend fun setCurrentAccount(token: String?) {
        currentAccountToken = token
        _locale = withContext(Dispatchers.IO) { loadLocale(token) }
    }

    private fun loadLocale(token: String?): String? {
        return token?.let { accounts.accounts().getAccount(it)?.locale }
            ?.let { locale -> DiscordLocale.checkDiscordLocale(locale) }
    }

    init {
        scope.launch {
            _locale = loadLocale(currentAccountToken)
        }
    }

    companion object {
        const val USER_TOKEN_KEY = "user_token"
    }
}
