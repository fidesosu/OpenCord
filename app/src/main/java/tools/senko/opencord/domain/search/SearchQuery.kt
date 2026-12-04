package tools.senko.opencord.domain.search

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import java.time.ZoneId

/** What Discord's message search can look for, as picked on the search screen */
@Immutable
data class SearchQuery(
    val content: String = "",
    val authorIds: Set<Long> = emptySet(),
    val mentionIds: Set<Long> = emptySet(),
    /** Guild searches only; empty means every channel */
    val channelIds: Set<Long> = emptySet(),
    val has: Set<Has> = emptySet(),
    /** Messages sent before this day (the day itself not included) */
    val before: LocalDate? = null,
    /** Messages sent after this day (the day itself not included) */
    val after: LocalDate? = null,
) {
    enum class Has(val value: String) {
        Link("link"),
        Embed("embed"),
        File("file"),
        Image("image"),
        Video("video"),
        Sound("sound"),
        Sticker("sticker"),
        Poll("poll"),
    }

    val isEmpty: Boolean
        get() = content.isBlank() && authorIds.isEmpty() && mentionIds.isEmpty() &&
            channelIds.isEmpty() && has.isEmpty() && before == null && after == null

    /** Query parameters for the search endpoints, newest first, starting at result [offset] */
    fun parameters(offset: Int, zone: ZoneId = ZoneId.systemDefault()): List<Pair<String, String>> = buildList {
        content.trim().takeIf { it.isNotEmpty() }?.let { add("content" to it) }
        authorIds.forEach { add("author_id" to it.toString()) }
        mentionIds.forEach { add("mentions" to it.toString()) }
        channelIds.forEach { add("channel_id" to it.toString()) }
        has.forEach { add("has" to it.value) }
        before?.let { add("max_id" to snowflakeAt(it, zone).toString()) }
        after?.let { add("min_id" to snowflakeAt(it.plusDays(1), zone).toString()) }
        add("sort_by" to "timestamp")
        add("sort_order" to "desc")
        add("include_nsfw" to "true")
        if (offset > 0) add("offset" to offset.toString())
    }

    companion object {
        /** Discord returns 25 results per page, and no more than this many in total */
        const val PAGE_SIZE = 25
        const val MAX_OFFSET = 9975

        private const val DISCORD_EPOCH_MS = 1420070400000L

        /** The smallest snowflake of the moment [day] starts in [zone] */
        fun snowflakeAt(day: LocalDate, zone: ZoneId): Long {
            val millis = day.atStartOfDay(zone).toInstant().toEpochMilli()
            return (millis - DISCORD_EPOCH_MS).coerceAtLeast(0) shl 22
        }
    }
}
