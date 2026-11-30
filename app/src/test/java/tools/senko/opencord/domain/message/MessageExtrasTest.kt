package tools.senko.opencord.domain.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tools.senko.opencord.rest.models.message.ApiMessageExtras

class MessageExtrasTest {
    private fun extras(json: String) = ApiMessageExtras.fromJson(json)!!

    @Test
    fun forwardedMessage() {
        val forward = extras(
            """{"message_reference":{"type":1,"channel_id":"1","message_id":"2"},
               "message_snapshots":[{"message":{"content":"hello **there**","attachments":[],"embeds":[],"type":0}}]}""",
        ).forward
        assertEquals("hello **there**", forward?.content)
    }

    @Test
    fun aReplyIsNotAForward() {
        assertNull(extras("""{"message_reference":{"type":0,"channel_id":"1","message_id":"2"}}""").forward)
    }

    @Test
    fun stickers() {
        val stickers = extras("""{"sticker_items":[{"id":"7","name":"wave","format_type":4},{"id":"8","name":"anim","format_type":3}]}""").domainStickers
        assertEquals("https://media.discordapp.net/stickers/7.gif?size=160", stickers[0].url)
        assertTrue(stickers[1].isLottie)
    }

    @Test
    fun pollWithResults() {
        val poll = extras(
            """{"poll":{"question":{"text":"Tea or coffee?"},
               "answers":[{"answer_id":1,"poll_media":{"text":"Tea","emoji":{"name":"🍵"}}},{"answer_id":2,"poll_media":{"text":"Coffee"}}],
               "expiry":"2099-01-01T00:00:00+00:00","allow_multiselect":false,
               "results":{"is_finalized":false,"answer_counts":[{"id":1,"count":3,"me_voted":true},{"id":2,"count":1,"me_voted":false}]}}}""",
        ).domainPoll!!
        assertEquals("Tea or coffee?", poll.question)
        assertEquals(4, poll.totalVotes)
        assertEquals("🍵", poll.answers[0].emoji)
        assertTrue(poll.meVoted)
        assertFalse(poll.ended)
    }

    @Test
    fun roundTripsThroughTheCacheColumn() {
        val original = extras("""{"sticker_items":[{"id":"7","name":"wave","format_type":1}]}""")
        assertEquals(original, ApiMessageExtras.fromJson(original.toJson()))
    }
}
