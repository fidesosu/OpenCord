package tools.senko.opencord.db.dao

import androidx.room.*
import tools.senko.opencord.db.entity.EntityAccount

@Dao
interface AccountsDao {
    // --------------- Inserts ---------------
    @Insert(
        onConflict = OnConflictStrategy.REPLACE,
        entity = EntityAccount::class,
    )
    fun insertAccount(account: EntityAccount)

    // --------------- Updates ---------------
    @Query("UPDATE accounts SET cookies = :cookies WHERE token = :token")
    fun setCookies(token: String, cookies: String)

    @Query("UPDATE accounts SET locale = :locale WHERE token = :token")
    fun setLocale(token: String, locale: String?)

    /** Discord refreshed the account's token: keep the same row under the new one */
    @Query("UPDATE accounts SET token = :newToken WHERE token = :oldToken")
    fun replaceToken(oldToken: String, newToken: String)

    /** Updates what's shown for an account, keeping its cookies, fingerprint and locale */
    @Query(
        "UPDATE accounts SET user_id = :userId, username = :username, display_name = :displayName, " +
            "discriminator = :discriminator, avatar_url = :avatarUrl WHERE token = :token",
    )
    fun updateProfile(
        token: String,
        userId: Long,
        username: String,
        displayName: String?,
        discriminator: String,
        avatarUrl: String,
    )

    // --------------- Deletes ---------------
    @Query("DELETE FROM accounts WHERE token = :token")
    fun deleteAccount(token: String)

    // --------------- Queries ---------------
    @Query("SELECT * FROM accounts")
    fun getAccounts(): List<EntityAccount>

    @Query("SELECT * FROM accounts WHERE token = :token LIMIT 1")
    fun getAccount(token: String): EntityAccount?

    @Query("SELECT cookies FROM accounts WHERE token = :token LIMIT 1")
    fun getCookies(token: String): String?
}
