package tools.senko.opencord.rest.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiRole(
    @SerialName("id")
    val id: ApiSnowflake,

    @SerialName("name")
    val name: String,

    /** RGB, 0 when the role has no color */
    @SerialName("color")
    val color: Int = 0,

    @SerialName("position")
    val position: Int = 0,

    /** Shown separately in the member list */
    @SerialName("hoist")
    val hoist: Boolean = false,

    @SerialName("permissions")
    val permissions: ApiPermissions = ApiPermissions(0),
)
