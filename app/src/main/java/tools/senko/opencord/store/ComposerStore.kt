package tools.senko.opencord.store

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import tools.senko.opencord.domain.message.DomainMessage

@Immutable
sealed interface ComposerMode {
    @Immutable
    data object Normal : ComposerMode

    @Immutable
    data class Reply(val message: DomainMessage, val mention: Boolean = true) : ComposerMode

    @Immutable
    data class Edit(val message: DomainMessage) : ComposerMode
}

/** What the chat input will do with the next message: send, reply or edit */
interface ComposerStore {
    val mode: StateFlow<ComposerMode>

    fun setMode(mode: ComposerMode)
}

class ComposerStoreImpl : ComposerStore {
    private val _mode = MutableStateFlow<ComposerMode>(ComposerMode.Normal)
    override val mode = _mode.asStateFlow()

    override fun setMode(mode: ComposerMode) {
        _mode.value = mode
    }
}
