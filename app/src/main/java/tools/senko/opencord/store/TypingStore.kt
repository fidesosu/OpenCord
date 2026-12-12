package tools.senko.opencord.store

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tools.senko.opencord.db.database.CacheDatabase
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.MessageCreateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.event.TypingStartEvent
import tools.senko.opencord.gateway.onEvent

/** Who is typing in which channel, from TYPING_START; entries expire on their own */
interface TypingStore {
    /** Display names of the users typing in [channelId], oldest first; never the current user */
    fun observeTyping(channelId: Long): Flow<List<String>>

    /** Forgets who was typing, for switching accounts */
    fun clear()
}

class TypingStoreImpl(
    gateway: DiscordGateway,
    private val cache: CacheDatabase,
) : TypingStore {
    private data class Typer(val userId: Long, val name: String)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val typing = MutableStateFlow<Map<Long, List<Typer>>>(emptyMap())
    private val expiryJobs = mutableMapOf<Pair<Long, Long>, Job>()
    private var myUserId: Long? = null

    override fun observeTyping(channelId: Long): Flow<List<String>> {
        return typing
            .map { channels -> channels[channelId].orEmpty().map { it.name } }
            .distinctUntilChanged()
    }

    private fun remove(channelId: Long, userId: Long) {
        typing.update { channels ->
            val remaining = channels[channelId].orEmpty().filter { it.userId != userId }
            if (remaining.isEmpty()) channels - channelId else channels + (channelId to remaining)
        }
    }

    override fun clear() {
        synchronized(expiryJobs) {
            expiryJobs.values.forEach { it.cancel() }
            expiryJobs.clear()
        }
        typing.value = emptyMap()
        myUserId = null
    }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            myUserId = event.data.user.id.value
        }

        gateway.onEvent<TypingStartEvent> { event ->
            val data = event.data
            val userId = data.userId.value
            if (userId == myUserId) return@onEvent
            val channelId = data.channelId.value

            val name = data.member?.nick
                ?: data.member?.user?.globalName
                ?: data.member?.user?.username
                ?: cache.users().getUser(userId)?.let { it.globalName ?: it.username }
                ?: return@onEvent

            typing.update { channels ->
                val current = channels[channelId].orEmpty()
                if (current.any { it.userId == userId }) channels
                else channels + (channelId to current + Typer(userId, name))
            }

            // Clients send TYPING_START about every 10 seconds while typing
            val key = channelId to userId
            synchronized(expiryJobs) {
                expiryJobs.remove(key)?.cancel()
                expiryJobs[key] = scope.launch {
                    delay(TYPING_TIMEOUT_MS)
                    remove(channelId, userId)
                    // A newer one would have cancelled this job, so the entry is still this one
                    synchronized(expiryJobs) { expiryJobs.remove(key) }
                }
            }
        }

        // Sending a message ends typing right away
        gateway.onEvent<MessageCreateEvent> { event ->
            val channelId = event.data.channelId.value
            val userId = event.data.author.id.value
            synchronized(expiryJobs) { expiryJobs.remove(channelId to userId)?.cancel() }
            remove(channelId, userId)
        }
    }

    private companion object {
        const val TYPING_TIMEOUT_MS = 10_500L
    }
}
