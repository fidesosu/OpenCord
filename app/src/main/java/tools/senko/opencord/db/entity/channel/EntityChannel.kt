package tools.senko.opencord.db.entity.channel

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import tools.senko.opencord.rest.models.ApiChannel

@Entity(
    tableName = "channels",
    indices = [
        Index(value = ["guild_id"]),
    ],
)
data class EntityChannel(
    // -------- Discord data -------- //
    @PrimaryKey
    val id: Long,

    @ColumnInfo(name = "guild_id")
    val guildId: Long,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "type")
    val type: Int,

    @ColumnInfo(name = "position")
    val position: Int,

    @ColumnInfo(name = "parent_id")
    val parentId: Long?,

    @ColumnInfo(name = "nsfw")
    val nsfw: Boolean,

    @ColumnInfo(name = "last_message_id")
    val lastMessageId: Long? = null,

    @ColumnInfo(name = "topic")
    val topic: String? = null,

    @ColumnInfo(name = "archived", defaultValue = "0")
    val archived: Boolean = false,

    @ColumnInfo(name = "locked", defaultValue = "0")
    val locked: Boolean = false,

    @ColumnInfo(name = "message_count")
    val messageCount: Int? = null,

    @ColumnInfo(name = "owner_id")
    val ownerId: Long? = null,

    // -------- DB relational data -------- //
    @ColumnInfo(name = "is_pins_stored")
    val pinsStored: Boolean,
)

fun ApiChannel.toEntity(guildId: Long): EntityChannel {
    return EntityChannel(
        id = id.value,
        guildId = this.guildId?.value ?: guildId,
        name = name,
        type = type,
        position = position,
        parentId = parentId?.value,
        nsfw = nsfw,
        lastMessageId = lastMessageId?.value,
        topic = topic,
        archived = threadMetadata?.archived ?: false,
        locked = threadMetadata?.locked ?: false,
        messageCount = messageCount,
        ownerId = ownerId?.value,
        pinsStored = false,
    )
}
