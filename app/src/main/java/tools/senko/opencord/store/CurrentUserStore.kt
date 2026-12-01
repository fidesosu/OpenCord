package tools.senko.opencord.store

import tools.senko.opencord.domain.user.DomainUserPrivate

import tools.senko.opencord.db.database.AccountDatabase
import tools.senko.opencord.db.entity.EntityAccount
import tools.senko.opencord.domain.user.DomainUser
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.manager.AccountManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

interface CurrentUserStore {
    fun observeCurrentUser(): Flow<DomainUser>

    suspend fun getCurrentUser(): DomainUser?

    /** Any Nitro tier: custom emoji from every server, animated emoji */
    val hasNitro: Boolean

    /** Forgets the current account's data, for switching accounts */
    fun clear()
}

class CurrentUserStoreImpl(
    gateway: DiscordGateway,
    accountManager: AccountManager,
    accountDatabase: AccountDatabase,
) : CurrentUserStore {
    private val events = MutableSharedFlow<DomainUser>(replay = 1)

    // TODO: implement db caching in refactor
    private var currentUser: DomainUser? = null

    override fun observeCurrentUser() = events
    override suspend fun getCurrentUser() = currentUser
    override val hasNitro get() = ((currentUser as? DomainUserPrivate)?.premiumType ?: 0) > 0

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun clear() {
        currentUser = null
        events.resetReplayCache()
    }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            event.data.user.toDomain().also {
                currentUser = it
                events.emit(it)

                // An update, not a replace: that would wipe the account's cookies and fingerprint
                val token = accountManager.currentAccountToken ?: return@also
                accountDatabase.accounts().updateProfile(
                    token = token,
                    userId = it.id,
                    username = it.username,
                    displayName = it.globalName,
                    discriminator = it.discriminator,
                    avatarUrl = it.avatarUrl,
                )
            }
        }
    }
}
