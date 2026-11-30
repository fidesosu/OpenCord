package tools.senko.opencord.domain.message

import androidx.compose.runtime.Immutable
import tools.senko.opencord.domain.attachment.DomainAttachment
import tools.senko.opencord.domain.attachment.toDomain
import tools.senko.opencord.domain.embed.DomainEmbed
import tools.senko.opencord.domain.embed.toDomain
import tools.senko.opencord.rest.models.message.ApiMessageExtras

/** A forwarded message: a copy of another message, shown under a "Forwarded" label */
@Immutable
data class DomainForward(
    val content: String,
    val attachments: List<DomainAttachment>,
    val embeds: List<DomainEmbed>,
)

@Immutable
data class DomainSticker(
    val id: Long,
    val name: String,
    /** 1 PNG, 2 APNG, 3 Lottie, 4 GIF */
    val formatType: Int,
) {
    /** Lottie stickers are animations OpenCord can't play; they show their name instead */
    val isLottie: Boolean get() = formatType == 3

    val url: String
        get() = "https://media.discordapp.net/stickers/$id.${if (formatType == 4) "gif" else "png"}?size=160"
}

@Immutable
data class DomainPoll(
    val question: String,
    val answers: List<Answer>,
    val allowMultiselect: Boolean,
    val finalized: Boolean,
    /** Epoch millis, or null without an end */
    val expiresAt: Long?,
) {
    @Immutable
    data class Answer(val id: Int, val text: String, val emoji: String?, val votes: Int, val meVoted: Boolean)

    val totalVotes: Int get() = answers.sumOf { it.votes }
    val meVoted: Boolean get() = answers.any { it.meVoted }
    val ended: Boolean get() = finalized || (expiresAt != null && expiresAt < System.currentTimeMillis())
}

val ApiMessageExtras.forward: DomainForward?
    get() {
        if (reference?.type != 1) return null
        val message = snapshots.firstOrNull()?.message ?: return null
        return DomainForward(
            content = message.content,
            attachments = message.attachments.map { it.toDomain() },
            embeds = message.embeds.map { it.toDomain() },
        )
    }

val ApiMessageExtras.domainStickers: List<DomainSticker>
    get() = stickers.map { DomainSticker(it.id.value, it.name, it.formatType) }

val ApiMessageExtras.domainPoll: DomainPoll?
    get() {
        val poll = poll ?: return null
        val counts = poll.results?.counts.orEmpty().associateBy { it.id }
        return DomainPoll(
            question = poll.question.text.orEmpty(),
            answers = poll.answers.map { answer ->
                val count = counts[answer.answerId]
                DomainPoll.Answer(
                    id = answer.answerId,
                    text = answer.media.text.orEmpty(),
                    // Custom emoji have an id; only unicode ones are shown here
                    emoji = answer.media.emoji?.takeIf { it.id == null }?.name,
                    votes = count?.count ?: 0,
                    meVoted = count?.meVoted ?: false,
                )
            },
            allowMultiselect = poll.allowMultiselect,
            finalized = poll.results?.finalized ?: false,
            expiresAt = poll.expiry?.let { runCatching { java.time.OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() },
        )
    }
