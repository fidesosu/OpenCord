package tools.senko.opencord.ui.viewmodel

import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import tools.senko.opencord.domain.permissions.DomainPermission
import androidx.compose.runtime.*
import androidx.lifecycle.viewModelScope
import tools.senko.opencord.domain.channel.DomainCategoryChannel
import tools.senko.opencord.domain.channel.DomainChannel
import tools.senko.opencord.domain.channel.DomainUnreadState
import tools.senko.opencord.manager.PersistentDataManager
import tools.senko.opencord.store.*
import tools.senko.opencord.ui.viewmodel.base.BasePersistenceViewModel
import tools.senko.opencord.util.collectIn
import kotlinx.coroutines.*


@Stable
class ChannelsViewModel(
    persistentDataManager: PersistentDataManager,
    private val channelStore: ChannelStore,
    private val guildStore: GuildStore,
    private val lastMessageStore: LastMessageStore,
    private val unreadStore: UnreadStore,
    private val permissionStore: PermissionStore,
) : BasePersistenceViewModel(persistentDataManager) {
    sealed interface State {
        object Unselected : State
        object Loading : State
        object Loaded : State
        object Error : State
    }

    @Stable
    class ChannelItemData(
        channel: DomainChannel,
        mentionCount: Int,
        var unreadListenerJob: Job? = null,
        var lastMessageListenerJob: Job? = null,
        var mentionCountListenerJob: Job? = null,
        private var lastUnreadMessageId: Long? = null,
        private var lastChannelMessageId: Long? = null,
        /** See [UnreadRules.isUnread] */
        private val readFloor: Long = 0L,
    ) {
        private val _isUnread: Boolean
            get() = (lastChannelMessageId ?: 0) > maxOf(lastUnreadMessageId ?: 0, readFloor)

        var channel by mutableStateOf(channel)
        var mentionCount by mutableStateOf(mentionCount)
        var isUnread by mutableStateOf(_isUnread)
            private set

        fun updateUnreadState(unreadState: DomainUnreadState?) {
            lastUnreadMessageId = unreadState?.lastMessageId
            mentionCount = unreadState?.mentionCount ?: 0
            isUnread = _isUnread
        }

        fun updateLastMessageId(lastMessageId: Long?) {
            this.lastChannelMessageId = lastMessageId
            isUnread = _isUnread
        }

        fun cancelJobs() {
            unreadListenerJob?.cancel()
            lastMessageListenerJob?.cancel()
            mentionCountListenerJob?.cancel()
        }
    }

    @Stable
    class CategoryItemData(
        channel: DomainCategoryChannel,
        collapsed: Boolean,
        subChannels: List<ChannelItemData>?,
    ) {
        var channel by mutableStateOf(channel)
        var collapsed by mutableStateOf(collapsed)
        var channels = mutableStateMapOf<Long, ChannelItemData>()

        val channelsSorted by derivedStateOf {
            channels.values.sortedWith { a, b -> a.channel compareTo b.channel }
        }

        init {
            if (subChannels != null) {
                channels.putAll(subChannels.associateBy { it.channel.id })
            }
        }
    }

    var state by mutableStateOf<State>(State.Unselected)
        private set

    var selectedChannelId by mutableStateOf(0L)
        private set

    var guildName by mutableStateOf("")
        private set
    var guildBannerUrl by mutableStateOf<String?>(null)
        private set
    var guildBoostLevel by mutableStateOf(0)
        private set

    val categoryChannels = mutableStateMapOf<Long, CategoryItemData>()
    val noCategoryChannels = mutableStateMapOf<Long, ChannelItemData>()

    // Dual reference to all channel items for events updating state
    private val allChannelItems = mutableMapOf<Long, ChannelItemData>()

    fun load() {
        updateSelectedChannel()
        if (persistentGuildId <= 0L) return

        viewModelScope.coroutineContext.cancelChildren()
        viewModelScope.launch {
            state = State.Loading
            withContext(Dispatchers.IO) {
                try {
                    val guild = guildStore.fetchGuild(persistentGuildId)
                        ?: return@withContext

                    withContext(Dispatchers.Main) {
                        guildName = guild.name
                        guildBannerUrl = guild.bannerUrl
                        guildBoostLevel = guild.premiumTier
                    }

                    replaceChannels(channelStore.fetchChannels(persistentGuildId))
                } catch (e: Exception) {
                    e.printStackTrace()
                    withContext(Dispatchers.Main) {
                        state = State.Error
                    }
                }
            }
        }

        guildStore.observeGuild(persistentGuildId).collectIn(viewModelScope) { event ->
            event.fold(
                onAdd = {
                    guildName = it.name
                    guildBannerUrl = it.bannerUrl
                    guildBoostLevel = it.premiumTier
                },
                onUpdate = {
                    guildName = it.name
                    guildBannerUrl = it.bannerUrl
                    guildBoostLevel = it.premiumTier
                },
                onDelete = {
                    state = State.Unselected
                },
            )
        }

        channelStore.observeChannelsReplace(persistentGuildId).collectIn(viewModelScope) { channels ->
            replaceChannels(channels)
        }

        // Roles or overwrites changed: rebuild the list from the cache with the new visibility
        permissionStore.version.drop(1).debounce(300).collectIn(viewModelScope) {
            replaceChannels(channelStore.fetchChannels(persistentGuildId))
        }

        channelStore.observeChannels(persistentGuildId).collectIn(viewModelScope) { event ->
            state = State.Loaded
            event.fold(
                onAdd = { channel ->
                    if (channel is DomainCategoryChannel) {
                        categoryChannels[channel.id] = CategoryItemData(
                            channel = channel,
                            collapsed = false,
                            subChannels = null,
                        )
                    } else {
                        if (!canView(channel.id)) return@fold
                        val item = makeAliveChannelItem(channel)

                        // Remove from its old place
                        allChannelItems.remove(channel.id)?.let { old ->
                            old.cancelJobs()
                            old.channel.parentId
                                ?.let { categoryChannels[it]?.channels?.remove(channel.id) }
                                ?: noCategoryChannels.remove(channel.id)
                        }

                        allChannelItems[channel.id] = item
                        channel.parentId
                            ?.let { categoryChannels[it]?.channels?.set(channel.id, item) }
                            ?: noCategoryChannels.set(channel.id, item)
                    }
                },
                onUpdate = { channel ->
                    if (channel is DomainCategoryChannel) {
                        categoryChannels.compute(channel.id) { _, categoryItem ->
                            categoryItem?.apply {
                                this.channel = channel
                            } ?: CategoryItemData(
                                channel = channel,
                                collapsed = false,
                                subChannels = allChannelItems.values.filter { channelItem ->
                                    if (channelItem.channel is DomainCategoryChannel)
                                        false
                                    else {
                                        channelItem.channel.parentId == channel.id
                                    }
                                },
                            )
                        }
                    } else {
                        allChannelItems[channel.id]?.channel = channel
                    }
                },
                onDelete = {
                    categoryChannels.remove(it)
                    val item = allChannelItems.remove(it) ?: return@fold
                    item.cancelJobs()
                    item.channel.parentId
                        ?.let { categoryId -> categoryChannels[categoryId]?.channels?.remove(it) }
                        ?: noCategoryChannels.remove(it)
                },
            )
        }
    }

    private suspend fun makeAliveChannelItem(channel: DomainChannel): ChannelItemData {
        if (channel is DomainCategoryChannel) {
            error("cannot make channel item from category channel")
        }

        val unreadState = unreadStore.getChannel(channel.id)
        val item = ChannelItemData(
            channel = channel,
            mentionCount = unreadState?.mentionCount ?: 0,
            lastUnreadMessageId = unreadState?.lastMessageId,
            lastChannelMessageId = lastMessageStore.getLastMessageId(channel.id),
            readFloor = permissionStore.joinedSnowflake(persistentGuildId),
        )

        item.unreadListenerJob = unreadStore.observeUnreadState(channel.id).collectIn(viewModelScope) { event ->
            event.fold(
                onAdd = item::updateUnreadState,
                onUpdate = { },
                onDelete = {
                    val categoryId = item.channel.parentId

                    if (categoryId != null) {
                        allChannelItems.remove(it)
                        categoryChannels[categoryId]?.channels?.remove(it)
                        item.cancelJobs()
                    }
                },
            )
        }

        item.lastMessageListenerJob = lastMessageStore.observeChannel(channel.id).collectIn(viewModelScope) { event ->
            event.fold(
                onAdd = { (_, messageId) -> item.updateLastMessageId(messageId) },
                onUpdate = { },
                onDelete = { /* Handled by UnreadStore listener */ },
            )
        }

        item.mentionCountListenerJob = unreadStore.observeMentionCount(channel.id).collectIn(viewModelScope) { event ->
            event.fold(
                onAdd = { item.mentionCount = it },
                onUpdate = { item.mentionCount += it },
                onDelete = {},
            )
        }

        return item
    }

    /** Unknown permissions (before the gateway connects) count as visible */
    private fun canView(channelId: Long) = permissionStore.can(channelId, DomainPermission.VIEW_CHANNEL)

    private suspend fun replaceChannels(allChannels: List<DomainChannel>) {
        val channels = allChannels.filter { canView(it.id) }
        val (categoryItems, channelItems) = channels
            .partition { it is DomainCategoryChannel }
            .let { (newCategories, newChannels) ->
                val channelItems = newChannels.associate {
                    it.id to makeAliveChannelItem(it)
                }

                val categoryItems = newCategories.filter { category ->
                    newChannels.any { it.parentId == category.id } ||
                        permissionStore.can(category.id, DomainPermission.MANAGE_CHANNELS)
                }.associate { category ->
                    category.id to CategoryItemData(
                        channel = category as DomainCategoryChannel,
                        collapsed = persistentCollapsedCategories.contains(category.id),
                        subChannels = channelItems.values.filter {
                            if (it.channel is DomainCategoryChannel)
                                false
                            else {
                                it.channel.parentId == category.id
                            }
                        },
                    )
                }

                categoryItems to channelItems
            }

        val noCategoryItems = channelItems
            .filterValues { it.channel.parentId == null }

        withContext(Dispatchers.Main) {
            synchronized(state) { // Needed or the old cached items can overwrite the new items from gw
                allChannelItems.values.forEach { it.cancelJobs() }
                allChannelItems.clear()
                allChannelItems.putAll(channelItems)

                categoryChannels.clear()
                categoryChannels.putAll(categoryItems)

                noCategoryChannels.clear()
                noCategoryChannels.putAll(noCategoryItems)
                state = State.Loaded
            }
        }
    }

    fun selectChannel(channelId: Long) {
        setOpenChannel(persistentGuildId, channelId)
    }

    /** The open channel, when it's in the guild shown here */
    private fun updateSelectedChannel() {
        val open = openChannel.value
        selectedChannelId = if (open.guildId == persistentGuildId) open.channelId else 0L
    }

    fun toggleCategory(categoryId: Long) {
        if (persistentCollapsedCategories.contains(categoryId))
            removePersistentCollapseCategory(categoryId)
        else {
            addPersistentCollapseCategory(categoryId)
        }

        categoryChannels[categoryId]?.apply { collapsed = !collapsed }
    }

    init {
        if (persistentGuildId != 0L) {
            load()
        }
        openChannel.collectIn(viewModelScope) { updateSelectedChannel() }
    }
}
