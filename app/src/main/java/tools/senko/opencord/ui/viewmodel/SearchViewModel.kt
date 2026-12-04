package tools.senko.opencord.ui.viewmodel

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.cachedIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import tools.senko.opencord.domain.channel.DomainAnnouncementChannel
import tools.senko.opencord.domain.channel.DomainChannel
import tools.senko.opencord.domain.channel.DomainForumChannel
import tools.senko.opencord.domain.channel.DomainTextChannel
import tools.senko.opencord.domain.channel.DomainThreadChannel
import tools.senko.opencord.domain.channel.DomainVoiceChannel
import tools.senko.opencord.domain.message.DomainMessage
import tools.senko.opencord.domain.message.toDomain
import tools.senko.opencord.domain.search.SearchQuery
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.GuildMemberChunkEvent
import tools.senko.opencord.manager.PersistentDataManager
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.store.ChannelStore
import tools.senko.opencord.store.ChatNavigator
import tools.senko.opencord.store.GuildStore
import tools.senko.opencord.store.MemberListRow
import tools.senko.opencord.store.MemberListStore
import tools.senko.opencord.store.PrivateChannelStore
import tools.senko.opencord.ui.viewmodel.base.BasePersistenceViewModel
import tools.senko.opencord.util.collectIn
import java.time.LocalDate

/**
 * Message search in the open channel's server, or in the open DM. It's opened from the panel
 * next to the chat, so it searches where the chat is. Filters are picked from lists (users,
 * channels), so they carry ids.
 */
@Stable
class SearchViewModel(
    persistentDataManager: PersistentDataManager,
    private val api: DiscordApiService,
    private val navigator: ChatNavigator,
    private val guilds: GuildStore,
    private val channels: ChannelStore,
    private val privateChannels: PrivateChannelStore,
    private val memberList: MemberListStore,
    private val gateway: DiscordGateway,
) : BasePersistenceViewModel(persistentDataManager) {
    /** What is searched: a guild ([guildId] set) or one DM channel */
    @Immutable
    data class Scope(val guildId: Long?, val channelId: Long, val name: String)

    @Immutable
    data class UserOption(val user: DomainUser, val nick: String?) {
        val label: String get() = nick ?: user.displayName
    }

    /** Null while unknown; [hasScope] false when there's nothing to search */
    var scope by mutableStateOf<Scope?>(null)
        private set
    var hasScope by mutableStateOf(true)
        private set

    var content by mutableStateOf("")
        private set
    var authors by mutableStateOf<Map<Long, String>>(emptyMap())
        private set
    var mentions by mutableStateOf<Map<Long, String>>(emptyMap())
        private set
    var inChannels by mutableStateOf<Map<Long, String>>(emptyMap())
        private set
    var has by mutableStateOf<Set<SearchQuery.Has>>(emptySet())
        private set
    var before by mutableStateOf<LocalDate?>(null)
        private set
    var after by mutableStateOf<LocalDate?>(null)
        private set

    /** The search shown in [results]; null before the first one */
    var searched by mutableStateOf<SearchQuery?>(null)
        private set
    var results by mutableStateOf<Flow<PagingData<DomainMessage>>>(emptyFlow())
        private set
    var totalResults by mutableStateOf<Int?>(null)
        private set

    /** Channel names of the guild, for the label above each result */
    var channelNames by mutableStateOf<Map<Long, String>>(emptyMap())
        private set
    var channelOptions by mutableStateOf<List<DomainChannel>>(emptyList())
        private set

    var userOptions by mutableStateOf<List<UserOption>>(emptyList())
        private set
    private var userQuery = ""
    private val searchedMembers = mutableMapOf<Long, UserOption>()
    private var memberSearchJob: Job? = null

    private fun currentQuery() = SearchQuery(
        content = content,
        authorIds = authors.keys,
        mentionIds = mentions.keys,
        channelIds = inChannels.keys,
        has = has,
        before = before,
        after = after,
    )

    val canSearch: Boolean
        get() = scope != null && !currentQuery().isEmpty

    fun updateContent(text: String) {
        content = text
    }

    fun toggleAuthor(option: UserOption) {
        authors = authors.toggled(option.user.id, option.label)
        search()
    }

    fun toggleMention(option: UserOption) {
        mentions = mentions.toggled(option.user.id, option.label)
        search()
    }

    fun toggleChannel(channel: DomainChannel) {
        inChannels = inChannels.toggled(channel.id, channel.name)
        search()
    }

    fun toggleHas(value: SearchQuery.Has) {
        has = if (value in has) has - value else has + value
        search()
    }

    fun updateBefore(day: LocalDate?) {
        before = day
        search()
    }

    fun updateAfter(day: LocalDate?) {
        after = day
        search()
    }

    fun clearFilters() {
        authors = emptyMap()
        mentions = emptyMap()
        inChannels = emptyMap()
        has = emptySet()
        before = null
        after = null
        search()
    }

    /** Runs the search with what's picked; an empty query clears the results */
    fun search() {
        val scope = scope ?: return
        val query = currentQuery()
        if (query.isEmpty) {
            searched = null
            totalResults = null
            results = emptyFlow()
            return
        }
        searched = query
        totalResults = null
        results = Pager(
            config = PagingConfig(
                pageSize = SearchQuery.PAGE_SIZE,
                prefetchDistance = 10,
                initialLoadSize = SearchQuery.PAGE_SIZE,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = { SearchPagingSource(scope, query) },
        ).flow.cachedIn(viewModelScope)
    }

    fun openMessage(message: DomainMessage) {
        val scope = scope ?: return
        navigator.open(scope.guildId ?: ChatNavigator.DIRECT_MESSAGES, message.channelId, message.id)
    }

    /** Users to pick for From/Mentions, matching [text] */
    fun updateUserQuery(text: String) {
        userQuery = text
        userOptions = rankUsers(text)
        val guildId = scope?.guildId ?: return
        if (text.isBlank()) return
        memberSearchJob?.cancel()
        memberSearchJob = viewModelScope.launch {
            delay(MEMBER_SEARCH_DELAY_MS)
            runCatching { gateway.searchGuildMembers(guildId, text) }
        }
    }

    private fun rankUsers(text: String): List<UserOption> {
        val scope = scope ?: return emptyList()
        val candidates = linkedMapOf<Long, UserOption>()
        if (scope.guildId == null) {
            privateChannels.getChannel(scope.channelId)?.recipients?.forEach {
                candidates[it.id] = UserOption(it, null)
            }
        } else {
            memberList.state.value
                ?.takeIf { it.guildId == scope.guildId }
                ?.rows?.values?.forEach { row ->
                    if (row is MemberListRow.Member) candidates[row.user.id] = UserOption(row.user, row.nick)
                }
            searchedMembers.values.forEach { candidates.putIfAbsent(it.user.id, it) }
        }
        return Autocomplete.rank(candidates.values.toList(), text) {
            listOfNotNull(it.user.username, it.user.globalName, it.nick)
        }.take(MAX_USER_OPTIONS)
    }

    private inner class SearchPagingSource(
        private val scope: Scope,
        private val query: SearchQuery,
    ) : PagingSource<Int, DomainMessage>() {
        override fun getRefreshKey(state: PagingState<Int, DomainMessage>) = null

        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, DomainMessage> {
            return try {
                val offset = params.key ?: 0
                val result = api.searchMessages(scope.guildId, scope.channelId, query, offset)
                totalResults = result.totalResults
                // The hit is the first message of each group
                val messages = result.messages.mapNotNull { it.firstOrNull()?.toDomain() }
                val next = offset + SearchQuery.PAGE_SIZE
                LoadResult.Page(
                    data = messages,
                    prevKey = null,
                    nextKey = next.takeIf { messages.isNotEmpty() && it < result.totalResults && it <= SearchQuery.MAX_OFFSET },
                )
            } catch (e: Exception) {
                e.printStackTrace()
                LoadResult.Error(e)
            }
        }
    }

    init {
        val open = openChannel.value
        val guildId = open.guildId.takeIf { it > 0 }
        viewModelScope.launch {
            scope = when {
                guildId != null -> Scope(guildId, open.channelId, guilds.fetchGuild(guildId)?.name ?: "")
                open.channelId > 0 -> {
                    val dm = privateChannels.getChannel(open.channelId) ?: privateChannels.fetchChannel(open.channelId)
                    dm?.let { Scope(null, it.id, it.name) }
                }
                else -> null
            }
            hasScope = scope != null
            if (guildId != null) {
                val all = runCatching { channels.fetchChannels(guildId) }.getOrDefault(emptyList())
                channelNames = all.associate { it.id to it.name }
                channelOptions = all.filter {
                    it is DomainTextChannel || it is DomainAnnouncementChannel || it is DomainForumChannel ||
                        it is DomainVoiceChannel || (it is DomainThreadChannel && !it.archived)
                }
            }
            userOptions = rankUsers(userQuery)
        }

        gateway.events.filterIsInstance<GuildMemberChunkEvent>().collectIn(viewModelScope) { event ->
            if (event.data.guildId.value != scope?.guildId) return@collectIn
            for (member in event.data.members) {
                val user = member.user?.toDomain() ?: continue
                searchedMembers[user.id] = UserOption(user, member.nick)
            }
            userOptions = rankUsers(userQuery)
        }
    }

    private fun Map<Long, String>.toggled(id: Long, label: String) =
        if (id in this) this - id else this + (id to label)

    private companion object {
        const val MEMBER_SEARCH_DELAY_MS = 300L
        const val MAX_USER_OPTIONS = 25
    }
}
