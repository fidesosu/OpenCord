package tools.senko.opencord.gateway.event

import tools.senko.opencord.rest.models.user.settings.ApiUserSettingsPartial

data class UserSettingsUpdateEvent(
    val data: ApiUserSettingsPartial
) : Event
