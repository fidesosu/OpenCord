package tools.senko.opencord.store

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tools.senko.opencord.rest.models.ApiInvite
import tools.senko.opencord.rest.service.DiscordApiService

/**
 * Invites looked up by code, kept while the app runs, so a chat full of the same invite link
 * fetches it once and the dialog opens with it already there.
 */
interface InviteStore {
    /** The invite, or null when it's invalid or expired (or couldn't be fetched) */
    suspend fun get(code: String): ApiInvite?

    /** What [get] already found, without fetching */
    fun cached(code: String): ApiInvite?
}

class InviteStoreImpl(private val api: DiscordApiService) : InviteStore {
    private class Entry(val invite: ApiInvite?, val at: Long)

    private val entries = mutableMapOf<String, Entry>()
    private val mutex = Mutex()

    override fun cached(code: String): ApiInvite? = synchronized(entries) { entries[code]?.invite }

    override suspend fun get(code: String): ApiInvite? = mutex.withLock {
        val now = System.currentTimeMillis()
        synchronized(entries) { entries[code] }?.let { entry ->
            // Failures are tried again after a while; they may have been the network
            if (entry.invite != null || now - entry.at < RETRY_FAILED_MS) return entry.invite
        }
        val invite = try {
            api.getInvite(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        synchronized(entries) { entries[code] = Entry(invite, now) }
        invite
    }

    private companion object {
        const val RETRY_FAILED_MS = 60_000L
    }
}
