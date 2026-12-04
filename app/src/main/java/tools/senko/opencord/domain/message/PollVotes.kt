package tools.senko.opencord.domain.message

import tools.senko.opencord.rest.models.message.ApiPoll
import tools.senko.opencord.rest.models.message.ApiPollAnswerCount
import tools.senko.opencord.rest.models.message.ApiPollResults

object PollVotes {
    /**
     * [poll] with a vote for [answerId] [added] or taken back, from MESSAGE_POLL_VOTE_ADD/REMOVE.
     *
     * The user's own votes ([mine]) also come back as events. A vote made here was already
     * applied when voting, so one that matches meVoted changes nothing; one from another
     * device moves meVoted too. Unknown answers leave the poll as it is.
     */
    fun apply(poll: ApiPoll, answerId: Int, added: Boolean, mine: Boolean): ApiPoll {
        if (poll.answers.none { it.answerId == answerId }) return poll
        val results = poll.results ?: ApiPollResults()
        val existing = results.counts.firstOrNull { it.id == answerId }
        if (mine && (existing?.meVoted ?: false) == added) return poll

        val diff = if (added) 1 else -1
        val counts = if (existing == null) {
            results.counts + ApiPollAnswerCount(id = answerId, count = diff.coerceAtLeast(0), meVoted = mine && added)
        } else {
            results.counts.map {
                if (it.id != answerId) return@map it
                it.copy(
                    count = (it.count + diff).coerceAtLeast(0),
                    meVoted = if (mine) added else it.meVoted,
                )
            }
        }
        return poll.copy(results = results.copy(counts = counts))
    }
}
