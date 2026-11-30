package tools.senko.opencord.manager

import tools.senko.opencord.db.database.AccountDatabase
import tools.senko.opencord.util.throttle
import io.ktor.client.plugins.cookies.*
import io.ktor.http.*
import io.ktor.util.*
import io.ktor.util.date.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.min

interface AccountCookieManager : CookiesStorage {
    /**
     * Saves the loaded account's cookies and loads [token]'s instead (none when null), so one
     * account's cookies are never sent with, or saved under, another account
     */
    suspend fun switchAccount(token: String?)

    /** Discord refreshed the loaded account's token: keep saving under the new one */
    suspend fun replaceToken(oldToken: String, newToken: String)
}

class AccountCookieManagerImpl(
    private val accountManager: AccountManager,
    private val accountDatabase: AccountDatabase,
) : AccountCookieManager {
    private val cookies: MutableList<Cookie> = mutableListOf()
    private var oldestCookie = 0L
    private val coroutineScope = CoroutineScope(Dispatchers.IO)
    private val mutex = Mutex()

    /** The account [cookies] belong to; only changed while holding [mutex] */
    private var loadedToken: String? = null

    init {
        coroutineScope.launch {
            loadCookies()
        }
    }

    override suspend fun get(requestUrl: Url): List<Cookie> {
        return mutex.withLock {
            val date = GMTDate()
            if (date.timestamp >= oldestCookie) {
                cleanupCookies(date.timestamp)
            }

            @Suppress("INVISIBLE_MEMBER")
            cookies.filter { it.matches(requestUrl) }
        }
    }

    override suspend fun addCookie(requestUrl: Url, cookie: Cookie) {
        mutex.withLock {
            if (cookie.name.isBlank()) return@withLock

            @Suppress("INVISIBLE_MEMBER")
            cookies.removeAll { it.name == cookie.name && it.matches(requestUrl) }

            @Suppress("INVISIBLE_MEMBER")
            cookies.add(cookie.fillDefaults(requestUrl))

            cookie.expires?.timestamp?.let { expires ->
                if (oldestCookie > expires) {
                    oldestCookie = expires
                }
            }
        }

        throttledSaveCookies()
    }

    override fun close() {
        coroutineScope.launch {
            mutex.withLock {
                cleanupCookies(GMTDate().timestamp)
            }

            saveCookies()
        }
    }

    private fun cleanupCookies(timestamp: Long) {
        cookies.removeAll { cookie ->
            val expires = cookie.expires?.timestamp ?: return@removeAll false
            expires < timestamp
        }

        val newOldest = cookies.fold(Long.MAX_VALUE) { acc, cookie ->
            cookie.expires?.timestamp?.let { min(acc, it) } ?: acc
        }

        oldestCookie = newOldest
    }

    private suspend fun loadCookies() {
        mutex.withLock { load(accountManager.currentAccountToken) }
    }

    /** Replaces [cookies] with [token]'s saved ones. Call while holding [mutex] */
    private fun load(token: String?) {
        cookies.clear()
        oldestCookie = 0L
        loadedToken = token

        val stringCookies = token?.let { accountDatabase.accounts().getCookies(it) }
            ?: return

        stringCookies.split(",")
            .filter { it.isNotBlank() }
            .mapTo(cookies) { parseServerSetCookieHeader(it.decodeBase64String()) }
    }

    private fun render(): String = cookies.joinToString(",") {
        renderSetCookieHeader(it).encodeBase64()
    }

    override suspend fun switchAccount(token: String?) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                loadedToken?.let { accountDatabase.accounts().setCookies(it, render()) }
                load(token)
            }
        }
    }

    override suspend fun replaceToken(oldToken: String, newToken: String) {
        mutex.withLock {
            if (loadedToken == oldToken) loadedToken = newToken
        }
    }

    private val throttledSaveCookies = throttle(1000L, coroutineScope, ::saveCookies)

    private fun saveCookies() {
        coroutineScope.launch {
            // Read together, so a switch in between can't save one account's cookies under another
            mutex.withLock {
                val token = loadedToken ?: return@withLock
                accountDatabase.accounts().setCookies(token, render())
            }
        }
    }
}
