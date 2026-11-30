package tools.senko.opencord.rest.body

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class RelationshipBody(
    /** Null to send or accept a friend request; 2 to block */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val type: Int? = null,
)

@Serializable
data class FriendRequestBody(
    val username: String,

    /** Null for the new usernames (without #1234) */
    val discriminator: Int? = null,
)

@Serializable
data class OpenDmBody(
    @SerialName("recipients")
    val recipients: List<String>,
)
