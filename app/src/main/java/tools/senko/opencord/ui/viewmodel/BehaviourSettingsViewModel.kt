package tools.senko.opencord.ui.viewmodel

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.materiiapps.partial.Partial
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import tools.senko.opencord.R
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.domain.usersettings.DomainUserSettingsPartial
import tools.senko.opencord.manager.BehaviourPrefs
import tools.senko.opencord.manager.BehaviourSettings
import tools.senko.opencord.manager.QuickReactionMode
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.store.UserSettingsStore
import tools.senko.opencord.util.collectIn

/**
 * The settings' privacy and behaviour section: the device's own choices, and the two of Discord's
 * (synced with the official client) that the app follows here, developer mode and emoticons
 */
@Stable
class BehaviourSettingsViewModel(
    private val prefs: BehaviourPrefs,
    private val userSettingsStore: UserSettingsStore,
    private val toasts: ToastManager,
) : ViewModel() {
    val settings: StateFlow<BehaviourSettings> = prefs.settings

    /** Null until Discord's settings arrive (with READY); the switches are disabled until then */
    var developerMode by mutableStateOf<Boolean?>(null)
        private set
    var convertEmoticons by mutableStateOf<Boolean?>(null)
        private set

    fun setSendTyping(enabled: Boolean) = prefs.update { it.copy(sendTyping = enabled) }
    fun setAutoMarkRead(enabled: Boolean) = prefs.update { it.copy(autoMarkRead = enabled) }
    fun setQuickReactionMode(mode: QuickReactionMode) = prefs.update { it.copy(quickReactionMode = mode) }
    fun setQuickReaction(index: Int, emoji: DomainEmoji?) = prefs.setQuickReaction(index, emoji)

    fun setDeveloperMode(enabled: Boolean) {
        val previous = developerMode ?: return
        developerMode = enabled
        updateDiscord(
            partial = DomainUserSettingsPartial(developerMode = Partial.Value(enabled)),
            rollback = { developerMode = previous },
        )
    }

    fun setConvertEmoticons(enabled: Boolean) {
        val previous = convertEmoticons ?: return
        convertEmoticons = enabled
        updateDiscord(
            partial = DomainUserSettingsPartial(convertEmoticons = Partial.Value(enabled)),
            rollback = { convertEmoticons = previous },
        )
    }

    /** Shown right away; put back (with a toast) when Discord doesn't take it */
    private fun updateDiscord(partial: DomainUserSettingsPartial, rollback: () -> Unit) {
        viewModelScope.launch {
            try {
                userSettingsStore.updateUserSettings(partial)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                rollback()
                toasts.showToast(R.string.settings_behaviour_sync_failed)
            }
        }
    }

    init {
        userSettingsStore.observeUserSettings().collectIn(viewModelScope) {
            developerMode = it.developerMode
            convertEmoticons = it.convertEmoticons
        }
    }
}
