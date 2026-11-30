package tools.senko.opencord.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import tools.senko.opencord.domain.channel.DomainThreadChannel
import tools.senko.opencord.domain.channel.toDomain
import tools.senko.opencord.domain.message.DomainMessage
import tools.senko.opencord.domain.message.toDomain
import tools.senko.opencord.rest.models.ApiThreadSearchResult
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.store.ChannelStore

/**
 * The threads of a text channel, or the posts of a forum: active ones first, then archived
 * ones a page at a time.
 */
@Stable
class ThreadListViewModel(
    private val channelId: Long,
    private val api: DiscordApiService,
    private val channelStore: ChannelStore,
) : ViewModel() {
    sealed interface State {
        object Loading : State
        object Loaded : State
        object Error : State
    }

    @Immutable
    data class Item(
        val thread: DomainThreadChannel,
        /** Forum posts: the post itself */
        val firstMessage: DomainMessage?,
    )

    var state by mutableStateOf<State>(State.Loading)
        private set

    val active = mutableStateListOf<Item>()
    val archived = mutableStateListOf<Item>()

    var hasMoreArchived by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set

    fun load() {
        state = State.Loading
        viewModelScope.launch {
            try {
                val activeResult = api.searchThreads(channelId, archived = false)
                val archivedResult = api.searchThreads(channelId, archived = true)
                active.clear()
                active.addAll(store(activeResult))
                archived.clear()
                archived.addAll(store(archivedResult).filter { item -> active.none { it.thread.id == item.thread.id } })
                hasMoreArchived = archivedResult.hasMore
                state = State.Loaded
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                state = State.Error
            }
        }
    }

    fun loadMoreArchived() {
        if (loadingMore || !hasMoreArchived) return
        loadingMore = true
        viewModelScope.launch {
            try {
                val result = api.searchThreads(channelId, archived = true, offset = archived.size)
                archived.addAll(store(result))
                hasMoreArchived = result.hasMore
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                hasMoreArchived = false
            } finally {
                loadingMore = false
            }
        }
    }

    /** Caches the threads so they open without another request, and pairs them with their posts */
    private suspend fun store(result: ApiThreadSearchResult): List<Item> {
        channelStore.putThreads(result.threads)
        val firstMessages = result.firstMessages.associateBy { it.channelId.value }
        return result.threads.mapNotNull { thread ->
            val domain = thread.toDomain() as? DomainThreadChannel ?: return@mapNotNull null
            Item(domain, firstMessages[domain.id]?.toDomain())
        }
    }

    init {
        load()
    }
}
