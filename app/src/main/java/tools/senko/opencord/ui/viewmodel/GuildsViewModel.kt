package tools.senko.opencord.ui.viewmodel

import kotlinx.coroutines.flow.drop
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
import tools.senko.opencord.store.UserSettingsStore
import tools.senko.opencord.domain.guild.GuildEntry
import tools.senko.opencord.domain.guild.GuildOrder
import tools.senko.opencord.domain.usersettings.DomainGuildFolder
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
    private val persistence: PersistentDataManager,
    private val unreadStore: UnreadStore,
    private val lastMessageStore: LastMessageStore,
    private val permissionStore: PermissionStore,
    private val guildSettingsStore: GuildSettingsStore,
    private val api: DiscordApiService,
    private val toasts: ToastManager,
    private val userSettingsStore: UserSettingsStore,
) : BasePersistenceViewModel(persistence) {
    /** The user's folders and server order, from guild_folders */
    private var folders: List<DomainGuildFolder> = emptyList()
    private val folderItems = mutableMapOf<Long, GuildItem.Folder>()

    /** Every server's id, folded away or not, for the unread badges */
    private var allGuildIds by mutableStateOf<List<Long>>(emptyList())

    /** Puts the list together again from the servers, the folders and which folders are open */
    private fun rebuild() {
        val expanded = persistence.expandedFolders
        val items = mutableListOf<GuildItem>(GuildItem.Header, GuildItem.Divider)
        for (entry in GuildOrder.arrange(guildItemRefs.keys.toList(), folders)) {
            when (entry) {
                is GuildEntry.Single -> items += guildItemRefs.getValue(entry.guildId).apply { folder = null }
                is GuildEntry.Folder -> {
                    val id = entry.folder.id ?: continue
                    val guilds = entry.guildIds.map { guildItemRefs.getValue(it) }
                    val folder = folderItems.getOrPut(id) { GuildItem.Folder(id) }.apply {
                        name = entry.folder.name
                        color = entry.folder.color
                        this.guilds = guilds
                        this.expanded = id in expanded
                    }
                    items += folder
                    guilds.forEachIndexed { i, guild ->
                        guild.folder = GuildItem.InFolder(folder, last = i == guilds.lastIndex)
                        if (folder.expanded) items += guild
                    }
                }
            }
        }
        folderItems.keys.retainAll(items.mapNotNull { (it as? GuildItem.Folder)?.id }.toSet())
        listItems.clear()
        listItems.addAll(items)
        allGuildIds = guildItemRefs.keys.toList()
    }

    fun toggleFolder(id: Long) {
        val expanded = persistence.expandedFolders
        persistence.expandedFolders = if (id in expanded) expanded - id else expanded + id
        rebuild()
    }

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
            snapshotFlow { allGuildIds },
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
        // The server list follows a channel opened from elsewhere (a mention, a link, a
        // notification); DMs select the DM list. Only changes count, so browsing stays put on start
        openChannel.drop(1).collectIn(viewModelScope) { open ->
            when {
                open.guildId == DIRECT_MESSAGES_ID -> if (!directMessagesSelected) selectDirectMessages()
                open.guildId > 0L && (directMessagesSelected || persistentGuildId != open.guildId) ->
                    selectGuild(open.guildId)
            }
        }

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

            // Cached ones first, then those the gateway added meanwhile
            val addedEarly = guildItemRefs.toMap()
            guildItemRefs.clear()
            guildItemRefs.putAll(items.asSequence().map { it.data.id to it })
            guildItemRefs.putAll(addedEarly)
            rebuild()
            state = State.Loaded
        }

        observeUnreads()

        userSettingsStore.observeUserSettings().collectIn(viewModelScope) {
            if (it.guildFolders == folders) return@collectIn
            folders = it.guildFolders
            if (state == State.Loaded) rebuild()
        }

        guildStore.observeGuilds().collectIn(viewModelScope) { event ->
            event.fold(
                onAdd = {
                    val existingItem = guildItemRefs[it.id]

                    if (existingItem != null) {
                        existingItem.data = it
                    } else {
                        guildItemRefs[it.id] = GuildItem.Guild(it)
                        rebuild()
                    }
                },
                onUpdate = { guildItemRefs[it.id]?.data = it },
                onDelete = { guildId ->
                    guildItemRefs.remove(guildId) ?: return@fold
                    rebuild()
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

            /** The folder it's in, for the folder's background behind it */
            var folder by mutableStateOf<InFolder?>(null)

            override val key get() = data.id
        }

        @Immutable
        data class InFolder(val folder: Folder, val last: Boolean)

        /** A server folder: a 2x2 preview of its servers when closed, its servers below when open */
        @Stable
        class Folder(val id: Long) : GuildItem {
            var name by mutableStateOf<String?>(null)

            /** RGB, null for the default */
            var color by mutableStateOf<Int?>(null)
            var guilds by mutableStateOf<List<Guild>>(emptyList())
            var expanded by mutableStateOf(false)

            val unread get() = guilds.any { it.unread }
            val mentionCount get() = guilds.sumOf { it.mentionCount }
            val selected get() = guilds.any { it.selected }

            override val key get() = "folder-$id"
        }
    }
}
