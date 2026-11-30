package tools.senko.opencord.domain.channel

import androidx.compose.runtime.Immutable
import tools.senko.opencord.db.entity.channel.EntityChannel
import tools.senko.opencord.domain.Mentionable
import tools.senko.opencord.rest.models.ApiChannel
import tools.senko.opencord.rest.models.ApiChannelType

@Immutable
abstract class DomainChannel : Comparable<DomainChannel>, Mentionable {
    abstract val id: Long
    abstract val guildId: Long?
    abstract val name: String
    abstract val position: Int
    abstract val parentId: Long?

    override val formattedMention
        get() = "<#$id>"

    /**
     * The sorting priority of this channel type (lower is better).
     * Should always return the same for each type.
     * https://github.com/discord/discord-api-docs/issues/4613#issuecomment-1059997612
     */
    abstract val sortingPriority: Short

    override fun compareTo(other: DomainChannel): Int {
        val typeCmp = this.sortingPriority compareTo other.sortingPriority

        return if (typeCmp != 0) typeCmp else {
            val posCmp = this.position compareTo other.position

            if (posCmp != 0) posCmp else {
                this.id compareTo other.id
            }
        }
    }
}

fun ApiChannel.toDomain(): DomainChannel = domainChannel(
    id = id.value,
    guildId = guildId?.value,
    name = name,
    type = type,
    position = position,
    parentId = parentId?.value,
    nsfw = nsfw,
    topic = topic,
    archived = threadMetadata?.archived ?: false,
    locked = threadMetadata?.locked ?: false,
    messageCount = messageCount,
    ownerId = ownerId?.value,
)

fun EntityChannel.toDomain(): DomainChannel = domainChannel(
    id = id,
    guildId = guildId,
    name = name,
    type = type,
    position = position,
    parentId = parentId,
    nsfw = nsfw,
    topic = topic,
    archived = archived,
    locked = locked,
    messageCount = messageCount,
    ownerId = ownerId,
)

private fun domainChannel(
    id: Long,
    guildId: Long?,
    name: String,
    type: Int,
    position: Int,
    parentId: Long?,
    nsfw: Boolean,
    topic: String?,
    archived: Boolean,
    locked: Boolean,
    messageCount: Int?,
    ownerId: Long?,
): DomainChannel = when (type) {
    ApiChannelType.TEXT -> DomainTextChannel(id, guildId, name, position, parentId, nsfw, topic)
    ApiChannelType.ANNOUNCEMENT -> DomainAnnouncementChannel(id, guildId, name, position, parentId, nsfw, topic)
    ApiChannelType.VOICE -> DomainVoiceChannel(id, guildId, name, position, parentId, isStage = false)
    ApiChannelType.STAGE -> DomainVoiceChannel(id, guildId, name, position, parentId, isStage = true)
    ApiChannelType.CATEGORY -> DomainCategoryChannel(id, guildId, name, position)
    ApiChannelType.FORUM, ApiChannelType.MEDIA -> DomainForumChannel(
        id, guildId, name, position, parentId, nsfw, topic, isMedia = type == ApiChannelType.MEDIA,
    )
    ApiChannelType.ANNOUNCEMENT_THREAD, ApiChannelType.PUBLIC_THREAD, ApiChannelType.PRIVATE_THREAD ->
        DomainThreadChannel(
            id = id,
            guildId = guildId,
            name = name,
            parentId = parentId,
            archived = archived,
            locked = locked,
            messageCount = messageCount,
            ownerId = ownerId,
            isPrivate = type == ApiChannelType.PRIVATE_THREAD,
        )
    else -> DomainUnknownChannel(id, guildId, name, position, parentId, type)
}
