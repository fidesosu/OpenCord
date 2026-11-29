package tools.senko.opencord.ui.viewmodel.base

import androidx.lifecycle.ViewModel
import tools.senko.opencord.manager.PersistentDataManager

abstract class BasePersistenceViewModel(
    private val persistentDataManager: PersistentDataManager
) : ViewModel() {
    // TODO: migrate this to a store

    protected var persistentGuildId
        get() = persistentDataManager.persistentGuildId
        set(value) {
            persistentDataManager.persistentGuildId = value
        }

    protected var persistentChannelId
        get() = persistentDataManager.persistentChannelId
        set(value) {
            persistentDataManager.persistentChannelId = value
        }

    /** The channel open in the chat */
    protected val openChannel
        get() = persistentDataManager.openChannel

    protected fun setOpenChannel(guildId: Long, channelId: Long) {
        persistentDataManager.setOpenChannel(guildId, channelId)
    }

    protected var persistentCollapsedCategories
        get() = persistentDataManager.collapsedCategories
        set(value) {
            persistentDataManager.collapsedCategories = value
        }

    protected fun addPersistentCollapseCategory(id: Long) {
        persistentDataManager.addCollapsedCategory(id)
    }

    protected fun removePersistentCollapseCategory(id: Long) {
        persistentDataManager.removeCollapsedCategory(id)
    }
}
