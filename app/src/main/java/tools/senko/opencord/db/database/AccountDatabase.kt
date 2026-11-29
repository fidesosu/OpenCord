package tools.senko.opencord.db.database

import androidx.room.Database
import androidx.room.RoomDatabase
import tools.senko.opencord.db.dao.AccountsDao
import tools.senko.opencord.db.entity.EntityAccount

@Database(
    version = 1,
    entities = [
        EntityAccount::class,
    ],
    exportSchema = false,
)
abstract class AccountDatabase : RoomDatabase() {
    abstract fun accounts(): AccountsDao
}
