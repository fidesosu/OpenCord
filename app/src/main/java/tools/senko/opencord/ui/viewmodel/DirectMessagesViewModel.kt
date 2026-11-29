package tools.senko.opencord.ui.viewmodel

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import tools.senko.opencord.domain.channel.DomainPrivateChannel
import tools.senko.opencord.manager.PersistentDataManager
import tools.senko.opencord.store.PrivateChannelStore
import tools.senko.opencord.ui.viewmodel.base.BasePersistenceViewModel
import tools.senko.opencord.util.collectIn

@Stable
class DirectMessagesViewModel(
    privateChannelStore: PrivateChannelStore,
    persistentDataManager: PersistentDataManager,
) : BasePersistenceViewModel(persistentDataManager) {
    var channels by mutableStateOf(privateChannelStore.channels.value)
        private set

    /** The open DM, if the open channel is one */
    var selectedChannelId by mutableStateOf(0L)
        private set

    fun selectChannel(channelId: Long) {
        setOpenChannel(GuildsViewModel.DIRECT_MESSAGES_ID, channelId)
    }

    init {
        openChannel.collectIn(viewModelScope) { open ->
            selectedChannelId = if (open.guildId == GuildsViewModel.DIRECT_MESSAGES_ID) open.channelId else 0L
        }

        privateChannelStore.channels.collectIn(viewModelScope) {
            channels = it
        }
    }
}
