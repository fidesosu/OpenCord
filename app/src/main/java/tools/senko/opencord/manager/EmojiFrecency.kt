package tools.senko.opencord.manager

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji
import kotlin.math.pow

/**
 * The emoji used most (and most recently), from the input, reactions and :autocomplete:.
 * Kept on the device; Discord's own frecency lives in the protobuf settings, which aren't read yet.
 */
interface EmojiFrecency {
    /** Most used first */
    val frequent: StateFlow<List<DomainEmoji>>

    fun record(emoji: DomainEmoji)
}

class EmojiFrecencyImpl(private val prefs: SharedPreferences) : EmojiFrecency {
    private var entries = Frecency.decode(prefs.getString(KEY, null).orEmpty())

    private val _frequent = MutableStateFlow(current())
    override val frequent = _frequent.asStateFlow()

    private fun current(): List<DomainEmoji> {
        val used = Frecency.ranked(entries, System.currentTimeMillis()).mapNotNull(Frecency::emojiOf)
        // Something to start with until the user has reacted a few times
        return (used + DEFAULTS.map(::DomainUnicodeEmoji)).distinctBy(Frecency::keyOf)
    }

    @Synchronized
    override fun record(emoji: DomainEmoji) {
        val key = Frecency.keyOf(emoji) ?: return
        entries = Frecency.record(entries, key, System.currentTimeMillis())
        prefs.edit { putString(KEY, Frecency.encode(entries)) }
        _frequent.value = current()
    }

    private companion object {
        const val KEY = "emoji_frecency"
        val DEFAULTS = listOf("👍", "❤️", "😂", "😭", "💀", "⭐")
    }
}

/** The frecency math and storage format, separate so it can be tested without Android */
object Frecency {
    data class Entry(val key: String, val score: Double, val lastUsed: Long)

    /** Each use is worth half as much after this long */
    const val HALF_LIFE_MS = 7L * 24 * 60 * 60 * 1000
    const val MAX_ENTRIES = 48

    private fun decayed(entry: Entry, now: Long) =
        entry.score * 0.5.pow((now - entry.lastUsed).coerceAtLeast(0).toDouble() / HALF_LIFE_MS)

    fun record(entries: List<Entry>, key: String, now: Long): List<Entry> {
        val old = entries.find { it.key == key }
        val updated = Entry(key, (old?.let { decayed(it, now) } ?: 0.0) + 1.0, now)
        return (entries.filter { it.key != key } + updated)
            .sortedByDescending { decayed(it, now) }
            .take(MAX_ENTRIES)
    }

    fun ranked(entries: List<Entry>, now: Long): List<String> =
        entries.sortedByDescending { decayed(it, now) }.map { it.key }

    /** u:<emoji> for unicode, c:<id>:<1 if animated>:<name> for custom */
    fun keyOf(emoji: DomainEmoji): String? = when (emoji) {
        is DomainUnicodeEmoji -> "u:${emoji.emoji}"
        is DomainGuildEmoji -> "c:${emoji.id}:${if (emoji.animated) 1 else 0}:${emoji.name.orEmpty()}"
        else -> null
    }

    fun emojiOf(key: String): DomainEmoji? = when {
        key.startsWith("u:") -> DomainUnicodeEmoji(key.removePrefix("u:"))
        key.startsWith("c:") -> {
            val parts = key.removePrefix("c:").split(':', limit = 3)
            parts.getOrNull(0)?.toLongOrNull()?.let { id ->
                DomainGuildEmoji(id = id, name = parts.getOrNull(2), animated = parts.getOrNull(1) == "1")
            }
        }
        else -> null
    }

    fun encode(entries: List<Entry>) = entries.joinToString("\n") { "${it.key}\t${it.score}\t${it.lastUsed}" }

    fun decode(text: String): List<Entry> = text.lineSequence().mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size != 3) return@mapNotNull null
        Entry(parts[0], parts[1].toDoubleOrNull() ?: return@mapNotNull null, parts[2].toLongOrNull() ?: return@mapNotNull null)
    }.toList()
}
