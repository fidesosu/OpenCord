package tools.senko.opencord.db.database

import androidx.sqlite.db.SupportSQLiteDatabase

import androidx.room.migration.Migration

import androidx.room.Database
import androidx.room.RoomDatabase
import tools.senko.opencord.db.dao.AccountsDao
import tools.senko.opencord.db.entity.EntityAccount

@Database(
    version = 2,
    entities = [
        EntityAccount::class,
    ],
    exportSchema = false,
)
abstract class AccountDatabase : RoomDatabase() {
    abstract fun accounts(): AccountsDao

    companion object {
        /** Accounts must survive updates, so every schema change needs a migration */
        val MIGRATIONS = arrayOf(
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE accounts ADD COLUMN display_name TEXT")
                }
            },
        )
    }
}
