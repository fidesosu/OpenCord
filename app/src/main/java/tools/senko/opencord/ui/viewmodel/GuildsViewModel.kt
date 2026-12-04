package tools.senko.opencord.ui.viewmodel

import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.Dispatchers
import tools.senko.opencord.domain.channel.DomainUnreadState
import tools.senko.opencord.store.UnreadRules
import tools.senko.opencord.store.GuildSettingsStore
import tools.senko.opencord.notifications.GuildNotificationSettings
import tools.senko.opencord.notifications.NotificationRules
import tools.senko.opencord.store.PermissionStore
import tools.senko.opencord.store.can
import tools.senko.opencord.domain.permissions.DomainPermission
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.R
import tools.senko.opencord.store.LastMessageStore
import tools.senko.opencord.store.UnreadStore
import androidx.compose.runtime.*
import androidx.lifecycle.viewModelScope
import tools.senko.opencord.domain.guild.DomainGuild
import tools.senko.opencord.manager.PersistentDataManager
import tools.senko.opencord.store.GuildStore
import tools.senko.opencord.store.fold
import tools.senko.opencord.ui.viewmodel.base.BasePersistenceViewModel
import tools.senko.opencord.util.collectIn
import tools.senko.opencord.util.removeFirst
import kotlinx.coroutines.launch

@Stable
class GuildsViewModel(
    guildStore: GuildStore,
    persistentDataManager: PersistentDataManager,
    private val unreadStore: UnreadStore,
    private val lastMessageStore: LastMessageStore,
    private val permissionStore: PermissionStore,
    private val guildSettingsStore: GuildSettingsStore,
    private val api: DiscordApiService,
    private val toasts: ToastManager,
) : BasePersistenceViewModel(persistentDataManager) {
    /**
     * Where an invite to [guildId] leads: the open channel when it's in that server, otherwise
     * its oldest text channel where the user may create invites. Null when there's none.
     */
    fun inviteChannel(guildId: Long): Long? {
        val candidates = permissionStore.visibleChannels(guildId)
            .filter { it.type == 0 || it.type == 5 }
            .filter { permissionStore.can(it.id, DomainPermission.CREATE_INSTANT_INVITE) }
        val open = openChannel.value
        if (open.guildId == guildId && candidates.any { it.id == open.channelId }) return open.channelId
        return candidates.minByOrNull { it.id }?.id
    }

    /** The server disappears from the list through GUILD_DELETE */
    fun leaveGuild(guildId: Long) {
        viewModelScope.launch {
            try {
                api.leaveGuild(guildId)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                toasts.showToast(R.string.guild_leave_failed)
            }
        }
    }

    var state by mutableStateOf<State>(State.Loading, referentialEqualityPolicy())
        private set

    // List of all items to display (not just guilds)
    val listItems = mutableStateListOf<GuildItem>()

    // Dual reference to all Guild items in listItems for performance
    private val guildItemRefs = mutableMapOf<Long, GuildItem.Guild>()

    /** Whether the DM list (the button above the guilds) is open */
    var directMessagesSelected by mutableStateOf(persistentGuildId == DIRECT_MESSAGES_ID)
        private set

    /** Unread messages across all DMs, for the badge on the DM button */
    var directMessagesMentions by mutableStateOf(0)
        private set

    /** Works out each guild's unread dot and mention badge from the channels the user can see */
    private fun computeUnreads(
        guildIds: List<Long>,
        states: Map<Long, DomainUnreadState>,
        lastIds: Map<Long, Long>,
        settings: Map<Long, GuildNotificationSettings>,
    ): Pair<Map<Long, UnreadRules.GuildUnread>, Int> {
        val now = System.currentTimeMillis()
        val byGuild = guildIds.associateWith { guildId ->
            UnreadRules.guildUnread(
                channels = permissionStore.visibleChannels(guildId),
                states = states,
                lastIds = lastIds,
                settings = settings[guildId],
                now = now,
                floor = permissionStore.joinedSnowflake(guildId),
            )
        }
        // Muted DMs don't add to the badge on the DM button
        val dmSettings = settings[0L]
        val dmMentions = states.values.sumOf { state ->
            val isDm = permissionStore.guildOf(state.channelId) == null && lastIds.containsKey(state.channelId)
            if (isDm && !NotificationRules.isMuted(dmSettings, listOf(state.channelId), now)) state.mentionCount else 0
        }
        return byGuild to dmMentions
    }

    private fun observeUnreads() {
        combine(
            unreadStore.states,
            lastMessageStore.lastMessageIds,
            permissionStore.version,
            guildSettingsStore.settings,
            snapshotFlow { listItems.mapNotNull { (it as? GuildItem.Guild)?.data?.id } },
        ) { states, lastIds, _, settings, guildIds -> UnreadInputs(guildIds, states, lastIds, settings) }
            .debounce(100)
            .map { computeUnreads(it.guildIds, it.states, it.lastIds, it.settings) }
            .flowOn(Dispatchers.Default)
            .collectIn(viewModelScope) { (byGuild, dmMentions) ->
                val now = System.currentTimeMillis()
                for ((guildId, summary) in byGuild) {
                    guildItemRefs[guildId]?.apply {
                        unread = summary.unread
                        mentionCount = summary.mentions
                        muted = guildSettingsStore.settings.value[guildId]?.isMuted(now) == true
                    }
                }
                directMessagesMentions = dmMentions
            }
    }

    private class UnreadInputs(
        val guildIds: List<Long>,
        val states: Map<Long, DomainUnreadState>,
        val lastIds: Map<Long, Long>,
        val settings: Map<Long, GuildNotificationSettings>,
    )

    /** Marks every channel the user can see in [guildId] read */
    fun markGuildRead(guildId: Long) {
        viewModelScope.launch {
            val lastIds = lastMessageStore.lastMessageIds.value
            val readUpTo = permissionStore.visibleChannels(guildId)
                .mapNotNull { channel -> lastIds[channel.id]?.let { channel.id to it } }
                .toMap()
            try {
                unreadStore.ackAll(readUpTo)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun selectDirectMessages() {
        persistentGuildId = DIRECT_MESSAGES_ID
        directMessagesSelected = true
        guildItemRefs.values
            .find { it.selected }
            ?.selected = false
    }

    fun selectGuild(guildId: Long) {
        persistentGuildId = guildId
        directMessagesSelected = false

        guildItemRefs.values
            .find { it.selected }
            ?.selected = false

        guildItemRefs[guildId]?.selected = true
    }

    init {
        viewModelScope.launch {
            val guilds = guildStore.fetchGuilds() // TODO: don't do anything w/o cache (keep Loading state)
            // The gateway may have added some already while the cache was read; a guild listed
            // twice would crash the list (its items are keyed by id)
            val items = guilds.filter { it.id !in guildItemRefs }.map {
                GuildItem.Guild(
                    guild = it,
                    selected = persistentGuildId == it.id,
                )
            }

            guildItemRefs.putAll(items.asSequence().map { it.data.id to it })
            val addedEarly = listItems.toList()
            listItems.clear()
            listItems.add(GuildItem.Header)
            listItems.add(GuildItem.Divider)
            listItems.addAll(items)
            listItems.addAll(addedEarly)
            state = State.Loaded
        }

        observeUnreads()

        guildStore.observeGuilds().collectIn(viewModelScope) { event ->
            event.fold(
                onAdd = {
                    val existingItem = guildItemRefs[it.id]

                    if (existingItem != null) {
                        existingItem.data = it
                    } else {
                        val item = GuildItem.Guild(it)
                        listItems.add(item)
                        guildItemRefs[it.id] = item
                    }
                },
                onUpdate = { guildItemRefs[it.id]?.data = it },
                onDelete = { guildId ->
                    val item = guildItemRefs.remove(guildId)
                        ?: return@fold

                    // Guaranteed if item retrieved
                    listItems.removeFirst { it === item }
                },
            )

            state = State.Loaded // Will have an effect on no-cache app load
        }
    }

    companion object {
        /** The persisted "guild" id while a DM is open */
        const val DIRECT_MESSAGES_ID = -1L
    }

    sealed interface State {
        object Loading : State
        object Loaded : State
        object Error : State
    }

    @Stable
    sealed interface GuildItem {
        val key: Any

        @Immutable
        object Header : GuildItem {
            override val key get() = "HEADER"
        }

        @Immutable
        object Divider : GuildItem {
            override val key get() = "DIVIDER"
        }

        @Stable
        class Guild(
            guild: DomainGuild,
            selected: Boolean = false,
        ) : GuildItem {
            var data by mutableStateOf(guild, neverEqualPolicy())
            var selected by mutableStateOf(selected)
            var unread by mutableStateOf(false)
            var mentionCount by mutableStateOf(0)

            /** Muted guilds are drawn faded */
            var muted by mutableStateOf(false)

            override val key get() = data.id
        }
    }
}
