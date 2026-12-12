package tools.senko.opencord.manager

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import tools.senko.opencord.domain.emoji.DomainEmoji

/** Where the message menu's quick reactions come from */
enum class QuickReactionMode {
    /** The emoji used most (see [EmojiFrecency]) */
    Frequent,

    /** The ones the user picked in the settings */
    Custom,
}

data class BehaviourSettings(
    /** Tell others "... is typing" while writing */
    val sendTyping: Boolean = true,
    /** Opening a channel (with its newest message on screen) marks it read */
    val autoMarkRead: Boolean = true,
    val quickReactionMode: QuickReactionMode = QuickReactionMode.Frequent,
    /** At most [MAX_QUICK_REACTIONS]; null for an empty slot */
    val customQuickReactions: List<DomainEmoji?> = List(MAX_QUICK_REACTIONS) { null },
) {
    companion object {
        const val MAX_QUICK_REACTIONS = 6
    }
}

/** App-side behaviour and privacy choices, kept on the device (not synced to Discord) */
class BehaviourPrefs(private val prefs: SharedPreferences) {
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<BehaviourSettings> = _settings.asStateFlow()

    private fun read(): BehaviourSettings {
        val custom = prefs.getString(KEY_CUSTOM_REACTIONS, null).orEmpty()
            .split('\n')
            .map { key -> key.takeIf { it.isNotEmpty() }?.let(Frecency::emojiOf) }
        return BehaviourSettings(
            sendTyping = prefs.getBoolean(KEY_SEND_TYPING, true),
            autoMarkRead = prefs.getBoolean(KEY_AUTO_MARK_READ, true),
            quickReactionMode = prefs.getString(KEY_QUICK_REACTION_MODE, null)
                ?.let { name -> QuickReactionMode.entries.find { it.name == name } }
                ?: QuickReactionMode.Frequent,
            customQuickReactions = List(BehaviourSettings.MAX_QUICK_REACTIONS) { custom.getOrNull(it) },
        )
    }

    @Synchronized
    fun update(transform: (BehaviourSettings) -> BehaviourSettings) {
        val new = transform(_settings.value)
        _settings.value = new
        prefs.edit {
            putBoolean(KEY_SEND_TYPING, new.sendTyping)
            putBoolean(KEY_AUTO_MARK_READ, new.autoMarkRead)
            putString(KEY_QUICK_REACTION_MODE, new.quickReactionMode.name)
            putString(
                KEY_CUSTOM_REACTIONS,
                new.customQuickReactions.joinToString("\n") { emoji -> emoji?.let(Frecency::keyOf).orEmpty() },
            )
        }
    }

    /** Puts [emoji] in quick reaction slot [index] (null empties it) */
    fun setQuickReaction(index: Int, emoji: DomainEmoji?) = update { settings ->
        val slots = settings.customQuickReactions.toMutableList()
        if (index !in slots.indices) return@update settings
        slots[index] = emoji
        settings.copy(customQuickReactions = slots)
    }

    private companion object {
        const val KEY_SEND_TYPING = "send_typing"
        const val KEY_AUTO_MARK_READ = "auto_mark_read"
        const val KEY_QUICK_REACTION_MODE = "quick_reaction_mode"
        const val KEY_CUSTOM_REACTIONS = "custom_quick_reactions"
    }
}
