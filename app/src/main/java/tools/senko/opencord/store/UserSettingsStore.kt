package tools.senko.opencord.store

import tools.senko.opencord.domain.usersettings.DomainUserSettings
import tools.senko.opencord.domain.usersettings.DomainUserSettingsPartial
import tools.senko.opencord.domain.usersettings.merge
import tools.senko.opencord.domain.usersettings.toDomain
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.event.UserSettingsUpdateEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.rest.models.user.settings.toApi
import tools.senko.opencord.rest.service.DiscordApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.withContext

interface UserSettingsStore {
    fun observeUserSettings(): Flow<DomainUserSettings>

    suspend fun getUserSettings(): DomainUserSettings?
    suspend fun updateUserSettings(settings: DomainUserSettingsPartial): DomainUserSettings

    /** Forgets the current account's data, for switching accounts */
    fun clear()
}

class UserSettingsStoreImpl(
    gateway: DiscordGateway,
    private val api: DiscordApiService,
) : UserSettingsStore {
    private val events = MutableSharedFlow<DomainUserSettings>(replay = 1)

    // TODO: implement db caching in refactor
    private var userSettings: DomainUserSettings? = null

    override fun observeUserSettings() = events
    override suspend fun getUserSettings() = userSettings

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun clear() {
        userSettings = null
        events.resetReplayCache()
    }

    override suspend fun updateUserSettings(settings: DomainUserSettingsPartial): DomainUserSettings {
        return withContext(Dispatchers.IO) {
            val newSettings = api.updateUserSettings(settings.toApi())

            newSettings.toDomain().also {
                userSettings = it
                events.emit(it)
            }
        }
    }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            event.data.userSettings.toDomain().also {
                userSettings = it
                events.emit(it)
            }
        }

        gateway.onEvent<UserSettingsUpdateEvent> { event ->
            userSettings?.merge(event.data.toDomain())?.also {
                userSettings = it
                events.emit(it)
            }
        }
    }
}
