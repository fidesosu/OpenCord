package tools.senko.opencord.ui.viewmodel

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import tools.senko.opencord.manager.PersistentDataManager
import tools.senko.opencord.store.CurrentUserStore
import tools.senko.opencord.store.MemberListRow
import tools.senko.opencord.store.MemberListStore
import tools.senko.opencord.store.PrivateChannelStore
import tools.senko.opencord.ui.viewmodel.base.BasePersistenceViewModel
import tools.senko.opencord.util.collectIn

@Stable
class MembersViewModel(
    private val memberListStore: MemberListStore,
    private val privateChannelStore: PrivateChannelStore,
    private val currentUserStore: CurrentUserStore,
    persistentDataManager: PersistentDataManager,
) : BasePersistenceViewModel(persistentDataManager) {
    /** Rows by list position; positions not loaded yet are missing */
    var rows by mutableStateOf<Map<Int, MemberListRow>>(emptyMap())
        private set
    var size by mutableStateOf(0)
        private set

    /** Whether the list is a DM's recipients, which aren't loaded from the gateway */
    private var showingDirectMessage = false

    /** Loads the list for the channel open in the chat */
    fun load() {
        val (guildId, channelId) = openChannel.value
        if (channelId <= 0L) return

        if (guildId == GuildsViewModel.DIRECT_MESSAGES_ID) {
            showingDirectMessage = true
            memberListStore.clear()
            viewModelScope.launch {
                val channel = privateChannelStore.fetchChannel(channelId) ?: return@launch
                val me = currentUserStore.getCurrentUser()
                val members = (listOfNotNull(me) + channel.recipients).map {
                    MemberListRow.Member(user = it, nick = null, color = null, status = null, presenceKnown = false)
                }
                rows = (listOf(MemberListRow.Group("members", "Members", members.size)) + members)
                    .withIndex()
                    .associate { it.index to it.value }
                size = members.size + 1
            }
        } else if (guildId > 0L) {
            showingDirectMessage = false
            viewModelScope.launch {
                // Sent over the gateway, which may be reconnecting; the list just stays as it is
                runCatching { memberListStore.subscribe(guildId, channelId) }
                    .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            }
        }
    }

    fun onRowVisible(index: Int) {
        if (showingDirectMessage) return
        viewModelScope.launch { memberListStore.ensureLoaded(index) }
    }

    init {
        memberListStore.state.collectIn(viewModelScope) { state ->
            if (showingDirectMessage) return@collectIn
            rows = state?.rows ?: emptyMap()
            size = state?.size ?: 0
        }
    }
}
