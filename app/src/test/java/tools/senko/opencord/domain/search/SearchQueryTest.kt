package tools.senko.opencord.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class SearchQueryTest {
    private val utc = ZoneOffset.UTC

    @Test
    fun emptyQueryOnlySorts() {
        assertTrue(SearchQuery().isEmpty)
        assertTrue(SearchQuery(content = "   ").isEmpty)
        assertEquals(
            listOf("sort_by" to "timestamp", "sort_order" to "desc", "include_nsfw" to "true"),
            SearchQuery().parameters(offset = 0, zone = utc),
        )
    }

    @Test
    fun filtersRepeatPerValue() {
        val params = SearchQuery(
            content = "  hello there ",
            authorIds = setOf(1, 2),
            mentionIds = setOf(3),
            channelIds = setOf(4),
            has = setOf(SearchQuery.Has.Image, SearchQuery.Has.Link),
        ).parameters(offset = 50, zone = utc)

        assertEquals("hello there", params.single { it.first == "content" }.second)
        assertEquals(listOf("1", "2"), params.filter { it.first == "author_id" }.map { it.second })
        assertEquals(listOf("3"), params.filter { it.first == "mentions" }.map { it.second })
        assertEquals(listOf("4"), params.filter { it.first == "channel_id" }.map { it.second })
        assertEquals(listOf("image", "link"), params.filter { it.first == "has" }.map { it.second })
        assertEquals("50", params.single { it.first == "offset" }.second)
        assertFalse(SearchQuery(authorIds = setOf(1)).isEmpty)
    }

    @Test
    fun snowflakesOfDays() {
        assertEquals(0L, SearchQuery.snowflakeAt(LocalDate.of(2015, 1, 1), utc))
        // Discord's documented example: 175928847299117063 was made on 2016-04-30 at 11:18 UTC
        val id = 175928847299117063L
        assertTrue(SearchQuery.snowflakeAt(LocalDate.of(2016, 4, 30), utc) < id)
        assertTrue(SearchQuery.snowflakeAt(LocalDate.of(2016, 5, 1), utc) > id)
    }

    @Test
    fun datesLeaveTheDayItselfOut() {
        val day = LocalDate.of(2016, 4, 30)
        val params = SearchQuery(before = day, after = day).parameters(offset = 0, zone = utc).toMap()
        assertEquals(SearchQuery.snowflakeAt(day, utc).toString(), params["max_id"])
        assertEquals(SearchQuery.snowflakeAt(day.plusDays(1), utc).toString(), params["min_id"])
    }
}
