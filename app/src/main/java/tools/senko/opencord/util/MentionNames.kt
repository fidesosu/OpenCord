package tools.senko.opencord.util

import java.util.concurrent.ConcurrentHashMap

/**
 * Names for mentions in message text (<@id>, <#id>, <@&id>), which only carry ids. Filled by
 * the stores as the gateway sends channels, roles and users, and read while rendering.
 */
object MentionNames {
    private val users = ConcurrentHashMap<Long, String>()
    private val channels = ConcurrentHashMap<Long, String>()
    private val roles = ConcurrentHashMap<Long, Role>()

    data class Role(val name: String, /** RGB, 0 for none */ val color: Int)

    fun user(id: Long): String? = users[id]
    fun channel(id: Long): String? = channels[id]
    fun role(id: Long): Role? = roles[id]

    fun putUser(id: Long, name: String) {
        users[id] = name
    }

    fun putChannel(id: Long, name: String) {
        if (name.isNotEmpty()) channels[id] = name
    }

    fun putRole(id: Long, name: String, color: Int) {
        roles[id] = Role(name, color)
    }

    fun clear() {
        users.clear()
        channels.clear()
        roles.clear()
    }
}

/** What a message's text is rendered with: the names of the users it mentions */
class MessageRenderContext(
    val users: Map<Long, String>,
)
