package tools.senko.opencord.domain.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import tools.senko.opencord.rest.models.message.ApiPoll
import tools.senko.opencord.rest.models.message.ApiPollAnswer
import tools.senko.opencord.rest.models.message.ApiPollAnswerCount
import tools.senko.opencord.rest.models.message.ApiPollMedia
import tools.senko.opencord.rest.models.message.ApiPollResults

class PollVotesTest {
    /** 3 votes for Tabs, one of them the user's */
    private val poll = ApiPoll(
        question = ApiPollMedia(text = "Tabs or spaces?"),
        answers = listOf(
            ApiPollAnswer(answerId = 1, media = ApiPollMedia(text = "Tabs")),
            ApiPollAnswer(answerId = 2, media = ApiPollMedia(text = "Spaces")),
        ),
        results = ApiPollResults(counts = listOf(ApiPollAnswerCount(id = 1, count = 3, meVoted = true))),
    )

    private fun ApiPoll.count(answerId: Int) = results?.counts?.firstOrNull { it.id == answerId }?.count
    private fun ApiPoll.meVoted(answerId: Int) = results?.counts?.firstOrNull { it.id == answerId }?.meVoted

    @Test
    fun `someone else's vote adds one and keeps the user's meVoted`() {
        val updated = PollVotes.apply(poll, 1, added = true, mine = false)
        assertEquals(4, updated.count(1))
        assertEquals(true, updated.meVoted(1))
    }

    @Test
    fun `the first vote for an answer adds its count`() {
        assertEquals(1, PollVotes.apply(poll, 2, added = true, mine = false).count(2))
    }

    @Test
    fun `a removed vote never goes below zero`() {
        assertEquals(2, PollVotes.apply(poll, 1, added = false, mine = false).count(1))
        assertEquals(0, PollVotes.apply(poll, 2, added = false, mine = false).count(2))
    }

    @Test
    fun `the user's own vote already shown here changes nothing`() {
        assertSame(poll, PollVotes.apply(poll, 1, added = true, mine = true))
        assertSame(poll, PollVotes.apply(poll, 2, added = false, mine = true))
    }

    @Test
    fun `the user's vote from another device moves meVoted`() {
        val voted = PollVotes.apply(poll, 2, added = true, mine = true)
        assertEquals(1, voted.count(2))
        assertEquals(true, voted.meVoted(2))

        val unvoted = PollVotes.apply(poll, 1, added = false, mine = true)
        assertEquals(2, unvoted.count(1))
        assertEquals(false, unvoted.meVoted(1))
    }

    @Test
    fun `a poll without results gets them`() {
        assertEquals(1, PollVotes.apply(poll.copy(results = null), 2, added = true, mine = false).count(2))
    }

    @Test
    fun `an unknown answer changes nothing`() {
        assertSame(poll, PollVotes.apply(poll, 9, added = true, mine = false))
    }
}
