package tools.senko.opencord.db.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import tools.senko.opencord.db.Converters
import tools.senko.opencord.db.dao.*
import tools.senko.opencord.db.entity.channel.EntityChannel
import tools.senko.opencord.db.entity.channel.EntityUnreadState
import tools.senko.opencord.db.entity.guild.EntityGuild
import tools.senko.opencord.db.entity.message.EntityAttachment
import tools.senko.opencord.db.entity.message.EntityEmbed
import tools.senko.opencord.db.entity.message.EntityMessage
import tools.senko.opencord.db.entity.reactions.EntityReaction
import tools.senko.opencord.db.entity.user.EntityUser

@Database(
    version = 2,
    entities = [
        EntityChannel::class,
        EntityGuild::class,
        EntityAttachment::class,
        EntityEmbed::class,
        EntityMessage::class,
        EntityUser::class,
        EntityUnreadState::class,
        EntityReaction::class,
    ],
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class CacheDatabase : RoomDatabase() {
    abstract fun users(): UsersDao
    abstract fun guilds(): GuildsDao
    abstract fun channels(): ChannelsDao
    abstract fun unreadStates(): UnreadStatesDao

    abstract fun messages(): MessagesDao
    abstract fun reactions(): ReactionsDao
    abstract fun attachments(): AttachmentsDao
    abstract fun embeds(): EmbedsDao
}
