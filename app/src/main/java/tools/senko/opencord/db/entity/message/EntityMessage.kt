package tools.senko.opencord.db.entity.message

import tools.senko.opencord.rest.models.message.extras
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import tools.senko.opencord.rest.models.message.ApiMessage

@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["channel_id"]),
        Index(value = ["author_id"]),
    ],
)
data class EntityMessage(
    // -------- Discord data -------- //
    @PrimaryKey
    val id: Long,

    @ColumnInfo(name = "channel_id")
    val channelId: Long,

    @ColumnInfo(name = "guild_id")
    val guildId: Long?,

    @ColumnInfo(name = "type")
    val type: Int,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long,

    @ColumnInfo(name = "pinned")
    val pinned: Boolean,

    @ColumnInfo(name = "content")
    val content: String,

    @ColumnInfo(name = "author_id")
    val authorId: Long,

    @ColumnInfo(name = "edited_timestamp")
    val editedTimestamp: Long?,

    @ColumnInfo(name = "referenced_message")
    val referencedMessageId: Long?,

    @ColumnInfo(name = "mentions_everyone")
    val mentionsEveryone: Boolean,

    /** Mentioned user ids, comma-separated (the users themselves are in the users table) */
    @ColumnInfo(name = "mention_ids", defaultValue = "")
    val mentionIds: String = "",

    /** A forward, stickers or a poll (ApiMessageExtras as JSON), when the message has them */
    @ColumnInfo(name = "extras_json")
    val extrasJson: String? = null,

    /** Mentioned role ids, comma-separated */
    @ColumnInfo(name = "mention_role_ids", defaultValue = "")
    val mentionRoleIds: String = "",

    // -------- OpenCord data -------- //
//    @ColumnInfo(name = "deleted")
//    val deleted: Boolean,

    // -------- DB relational data -------- //
    @ColumnInfo(name = "has_attachments")
    val hasAttachments: Boolean,

    @ColumnInfo(name = "has_embeds")
    val hasEmbeds: Boolean,
)

fun ApiMessage.toEntity(): EntityMessage {
    return EntityMessage(
        id = id.value,
        channelId = channelId.value,
        guildId = guildId?.value,
        type = type.value,
        timestamp = timestamp.toEpochMilliseconds(),
        pinned = pinned,
        content = content,
        authorId = author.id.value,
        editedTimestamp = editedTimestamp?.toEpochMilliseconds(),
        referencedMessageId = referencedMessage?.id?.value,
        mentionsEveryone = mentionEveryone,
        mentionIds = mentions.joinToString(",") { it.id.value.toString() },
        mentionRoleIds = mentionRoles.joinToString(",") { it.value.toString() },
        extrasJson = extras?.toJson(),
        hasAttachments = attachments.isNotEmpty(),
        hasEmbeds = embeds.isNotEmpty(),
    )
}

/** Parses a comma-separated id column */
fun String.toIdList(): List<Long> =
    if (isEmpty()) emptyList() else split(',').mapNotNull { it.toLongOrNull() }
