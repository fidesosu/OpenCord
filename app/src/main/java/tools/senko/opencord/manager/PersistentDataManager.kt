package tools.senko.opencord.manager

import kotlinx.coroutines.flow.asStateFlow

import kotlinx.coroutines.flow.StateFlow

import kotlinx.coroutines.flow.MutableStateFlow

import android.content.SharedPreferences
import tools.senko.opencord.manager.base.BasePreferenceManager

/** The channel open in the chat; [guildId] is -1 for DMs and 0 when nothing is open */
data class OpenChannel(val guildId: Long, val channelId: Long)

interface PersistentDataManager {
    /** The guild browsed in the drawer (-1: the DM list), not necessarily the open channel's */
    var persistentGuildId: Long
    var persistentChannelId: Long

    val openChannel: StateFlow<OpenChannel>
    fun setOpenChannel(guildId: Long, channelId: Long)
    var collapsedCategories: List<Long>
    fun addCollapsedCategory(id: Long)
    fun removeCollapsedCategory(id: Long)

    /** Server folders the user opened in the server list */
    var expandedFolders: Set<Long>
}

class PersistentDataManagerImpl(
    persistentPrefs: SharedPreferences
) : BasePreferenceManager(persistentPrefs), PersistentDataManager {
    override var persistentGuildId: Long
        get() = getLong(CURRENT_GUILD_ID_KEY, CURRENT_GUILD_ID_DEFAULT)
        set(value) {
            putLong(CURRENT_GUILD_ID_KEY, value)
        }

    override var persistentChannelId: Long
        get() = getLong(CURRENT_CHANNEL_ID_KEY, CURRENT_CHANNEL_ID_DEFAULT)
        set(value) {
            putLong(CURRENT_CHANNEL_ID_KEY, value)
        }

    private val _openChannel = MutableStateFlow(
        OpenChannel(
            // Saved before the browsed and open guilds were separate: the browsed one was the open one
            guildId = getLong(OPEN_GUILD_ID_KEY, persistentGuildId),
            channelId = persistentChannelId,
        ),
    )
    override val openChannel = _openChannel.asStateFlow()

    override fun setOpenChannel(guildId: Long, channelId: Long) {
        putLong(OPEN_GUILD_ID_KEY, guildId)
        putLong(CURRENT_CHANNEL_ID_KEY, channelId)
        _openChannel.value = OpenChannel(guildId, channelId)
    }

    override var collapsedCategories: List<Long>
        get() = getStringSet(COLLAPSED_CATEGORIES_ID_KEY, emptySet())!!
            .mapNotNull { it.toLongOrNull() }
        set(value) {
            putStringSet(
                COLLAPSED_CATEGORIES_ID_KEY,
                value.map { it.toString() }.toSet(),
            )
        }

    override fun addCollapsedCategory(id: Long) {
        collapsedCategories = collapsedCategories + id
    }

    override fun removeCollapsedCategory(id: Long) {
        collapsedCategories = collapsedCategories - id
    }

    override var expandedFolders: Set<Long>
        get() = getStringSet(EXPANDED_FOLDERS_KEY, emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet()
        set(value) {
            putStringSet(EXPANDED_FOLDERS_KEY, value.map { it.toString() }.toSet())
        }

    companion object {
        const val CURRENT_GUILD_ID_KEY = "current_guild_id"
        // Start on the DM list (Home), like the official client, rather than an empty panel
        const val CURRENT_GUILD_ID_DEFAULT = -1L

        const val CURRENT_CHANNEL_ID_KEY = "current_channel_id"
        const val OPEN_GUILD_ID_KEY = "open_guild_id"
        const val CURRENT_CHANNEL_ID_DEFAULT = 0L

        const val COLLAPSED_CATEGORIES_ID_KEY = "collapsed_categories"
        const val EXPANDED_FOLDERS_KEY = "expanded_folders"
    }
}
