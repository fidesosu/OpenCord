package tools.senko.opencord.store

import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.GuildCreateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.rest.models.ApiRole

/** Guild roles, from READY and GUILD_CREATE; kept in memory */
interface RoleStore {
    fun getRoles(guildId: Long): Map<Long, ApiRole>
}

class RoleStoreImpl(
    gateway: DiscordGateway,
) : RoleStore {
    private val rolesByGuild = mutableMapOf<Long, Map<Long, ApiRole>>()

    override fun getRoles(guildId: Long): Map<Long, ApiRole> {
        return synchronized(rolesByGuild) { rolesByGuild[guildId] } ?: emptyMap()
    }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            synchronized(rolesByGuild) {
                rolesByGuild.clear()
                for (guild in event.data.guilds) {
                    val roles = guild.roles ?: continue
                    rolesByGuild[guild.id.value] = roles.associateBy { it.id.value }
                }
            }
        }

        gateway.onEvent<GuildCreateEvent> { event ->
            val roles = event.data.roles ?: return@onEvent
            synchronized(rolesByGuild) {
                rolesByGuild[event.data.id.value] = roles.associateBy { it.id.value }
            }
        }
    }
}
