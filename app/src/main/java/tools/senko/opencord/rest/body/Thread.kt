package tools.senko.opencord.rest.body

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CreateThreadBody(
    val name: String,

    /** 11 = public thread; only used when starting one without a message */
    val type: Int? = null,

    /** Minutes of inactivity before it's archived */
    @SerialName("auto_archive_duration")
    val autoArchiveDuration: Int = 4320,

    /** A forum post's first message */
    val message: ThreadMessageBody? = null,
)

@Serializable
data class ThreadMessageBody(
    val content: String,
)
