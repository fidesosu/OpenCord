package tools.senko.opencord.ui.viewmodel

import androidx.compose.runtime.*
import androidx.lifecycle.viewModelScope
import tools.senko.opencord.manager.PersistentDataManager
import tools.senko.opencord.rest.body.MessageBody
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.ui.viewmodel.base.BasePersistenceViewModel
import tools.senko.opencord.util.throttle
import kotlinx.coroutines.launch

@Stable
class ChatInputViewModel(
    private val api: DiscordApiService,
    persistentDataManager: PersistentDataManager,
) : BasePersistenceViewModel(persistentDataManager) {
    var sendEnabled by mutableStateOf(true)
        private set
    var pendingContent by mutableStateOf("", neverEqualPolicy())
        private set

    fun setPendingMessage(content: String) {
        pendingContent = content
        startTyping()
    }

    fun sendMessage() {
        val content = pendingContent
        pendingContent = ""

        if (content.isBlank()) {
            return
        }

        sendEnabled = false

        val message = MessageBody(
            content = content,
        )

        viewModelScope.launch {
            api.postChannelMessage(
                channelId = persistentChannelId,
                body = message,
            )
            sendEnabled = true
        }
    }

    private val startTyping = throttle(9500, viewModelScope) {
        api.startTyping(persistentDataManager.persistentChannelId)
    }
}
