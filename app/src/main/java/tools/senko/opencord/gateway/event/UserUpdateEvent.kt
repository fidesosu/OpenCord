package tools.senko.opencord.gateway.event

import tools.senko.opencord.rest.models.user.ApiUser

data class UserUpdateEvent(
    val data: ApiUser
) : Event
