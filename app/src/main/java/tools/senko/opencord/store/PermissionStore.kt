package tools.senko.opencord.store

import tools.senko.opencord.rest.models.ApiMemberRoles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import tools.senko.opencord.domain.permissions.DomainPermission
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.ChannelCreateEvent
import tools.senko.opencord.gateway.event.ChannelDeleteEvent
import tools.senko.opencord.gateway.event.ChannelUpdateEvent
import tools.senko.opencord.gateway.event.GuildCreateEvent
import tools.senko.opencord.gateway.event.ThreadCreateEvent
import tools.senko.opencord.gateway.event.ThreadListSyncEvent
import tools.senko.opencord.gateway.event.ThreadUpdateEvent
import tools.senko.opencord.rest.models.ApiChannelType
import tools.senko.opencord.gateway.event.GuildDeleteEvent
import tools.senko.opencord.gateway.event.GuildMemberUpdateEvent
import tools.senko.opencord.gateway.event.GuildRoleCreateEvent
import tools.senko.opencord.gateway.event.GuildRoleDeleteEvent
import tools.senko.opencord.gateway.event.GuildRoleUpdateEvent
import tools.senko.opencord.gateway.event.GuildUpdateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.rest.models.ApiChannel
import tools.senko.opencord.rest.models.ApiGuild
import tools.senko.opencord.rest.models.ApiPermissionOverwrite

/**
 * The current user's permissions in guild channels, computed the way Discord does
 * (base role permissions, then @everyone, role and member overwrites).
 *
 * Everything is in memory and rebuilt from READY, so nothing is known before the gateway
 * connects; callers treat "unknown" ([channelPermissions] returning null) as allowed.
 */
interface PermissionStore {
    /** Changes whenever something affecting permissions or the channel list changes */
    val version: StateFlow<Int>

    /** The current user's permission bits in a guild channel, or null when unknown (or a DM) */
    fun channelPermissions(channelId: Long): Long?

    /** The current user's roles in a guild */
    fun myRoles(guildId: Long): Set<Long>

    /** Learns a channel (a thread) that didn't come from the gateway */
    fun putChannel(channel: ApiChannel)

    /** The guild a channel belongs to, when known */
    fun guildOf(channelId: Long): Long?

    /**
     * A snowflake for when the current user joined [guildId] (0 when unknown). Channels without
     * a read state only count as unread for messages after this, like in the official client.
     */
    fun joinedSnowflake(guildId: Long): Long

    /** [channelId], then the channel a thread is in and the category, as far as known */
    fun channelPath(channelId: Long): List<Long>

    /** The ids of the channels in [guildId] the current user can see, with their types */
    fun visibleChannels(guildId: Long): List<VisibleChannel>

    data class VisibleChannel(val id: Long, val type: Int, val parentId: Long?)
}

fun PermissionStore.can(channelId: Long, permission: DomainPermission): Boolean {
    val permissions = channelPermissions(channelId) ?: return true
    return permissions and permission.flags != 0L
}

class PermissionStoreImpl(
    gateway: DiscordGateway,
) : PermissionStore {
    private class GuildData(
        var ownerId: Long?,
        /** role id -> permission bits; the guild id is @everyone */
        val rolePermissions: MutableMap<Long, Long>,
        var myRoles: Set<Long>,
        var joinedSnowflake: Long,
        val channels: MutableMap<Long, ChannelData>,
    )

    private class ChannelData(
        val type: Int,
        val parentId: Long?,
        val overwrites: List<ApiPermissionOverwrite>,
    )

    private val lock = Any()
    private var myUserId: Long? = null
    private val guilds = mutableMapOf<Long, GuildData>()
    private val channelGuild = mutableMapOf<Long, Long>()

    private val _version = MutableStateFlow(0)
    override val version: StateFlow<Int> = _version.asStateFlow()

    // Worked out once per change: unread badges and the channel list ask on every message,
    // and the answers only differ after something below changed
    private val permissionCache = mutableMapOf<Long, Long>()
    private val visibleCache = mutableMapOf<Long, List<PermissionStore.VisibleChannel>>()

    private inline fun change(block: () -> Unit) {
        synchronized(lock) {
            block()
            permissionCache.clear()
            visibleCache.clear()
        }
        _version.update { it + 1 }
    }

    override fun myRoles(guildId: Long): Set<Long> = synchronized(lock) { guilds[guildId]?.myRoles.orEmpty() }

    override fun putChannel(channel: ApiChannel) {
        val guildId = channel.guildId?.value ?: return
        change { guilds[guildId]?.let { putChannel(guildId, it, channel) } }
    }

    override fun guildOf(channelId: Long): Long? = synchronized(lock) { channelGuild[channelId] }

    override fun joinedSnowflake(guildId: Long): Long = synchronized(lock) {
        guilds[guildId]?.joinedSnowflake ?: 0L
    }

    override fun channelPermissions(channelId: Long): Long? = synchronized(lock) {
        permissionCache[channelId]?.let { return it }
        val guildId = channelGuild[channelId] ?: return null
        val guild = guilds[guildId] ?: return null
        val channel = guild.channels[channelId] ?: return null
        // Threads have no overwrites of their own; they follow their channel
        val source = if (ApiChannelType.isThread(channel.type)) {
            channel.parentId?.let { guild.channels[it] } ?: return null
        } else channel
        computePermissions(guildId, guild, source).also { permissionCache[channelId] = it }
    }

    override fun channelPath(channelId: Long): List<Long> = synchronized(lock) {
        val guild = channelGuild[channelId]?.let { guilds[it] } ?: return listOf(channelId)
        buildList {
            var id: Long? = channelId
            while (id != null && size < 4) {
                add(id)
                id = guild.channels[id]?.parentId
            }
        }
    }

    override fun visibleChannels(guildId: Long): List<PermissionStore.VisibleChannel> = synchronized(lock) {
        visibleCache[guildId]?.let { return it }
        val guild = guilds[guildId] ?: return emptyList()
        guild.channels.mapNotNull { (id, channel) ->
            if (ApiChannelType.isThread(channel.type)) return@mapNotNull null
            val permissions = computePermissions(guildId, guild, channel)
            if (permissions and VIEW_CHANNEL == 0L) return@mapNotNull null
            PermissionStore.VisibleChannel(id, channel.type, channel.parentId)
        }.also { visibleCache[guildId] = it }
    }

    private fun computePermissions(guildId: Long, guild: GuildData, channel: ChannelData): Long =
        PermissionMath.compute(
            guildId = guildId,
            userId = myUserId,
            ownerId = guild.ownerId,
            rolePermissions = guild.rolePermissions,
            myRoles = guild.myRoles,
            overwrites = channel.overwrites,
        )

    private fun putGuild(guild: ApiGuild, me: ApiMemberRoles?) {
        val guildId = guild.id.value
        val existing = guilds[guildId]
        val data = GuildData(
            ownerId = guild.ownerId?.value ?: existing?.ownerId,
            rolePermissions = guild.roles?.associate { it.id.value to it.permissions.value }?.toMutableMap()
                ?: existing?.rolePermissions
                ?: mutableMapOf(),
            myRoles = me?.roles?.mapTo(mutableSetOf()) { it.value } ?: existing?.myRoles ?: emptySet(),
            joinedSnowflake = me?.joinedAt?.let(::isoToSnowflake) ?: existing?.joinedSnowflake ?: 0L,
            channels = existing?.channels ?: mutableMapOf(),
        )
        guild.channels?.let { channels ->
            data.channels.keys.forEach { channelGuild.remove(it) }
            data.channels.clear()
            channels.forEach { putChannel(guildId, data, it) }
        }
        guild.threads?.forEach { putChannel(guildId, data, it) }
        guilds[guildId] = data
    }

    private fun putChannel(guildId: Long, guild: GuildData, channel: ApiChannel) {
        val id = channel.id.value
        guild.channels[id] = ChannelData(
            type = channel.type,
            parentId = channel.parentId?.value,
            overwrites = channel.permissionOverwrites.orEmpty(),
        )
        channelGuild[id] = guildId
    }

    private fun meIn(guild: ApiGuild): ApiMemberRoles? {
        val userId = myUserId ?: return null
        return guild.members?.firstOrNull { it.id == userId }
    }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            change {
                guilds.clear()
                channelGuild.clear()
                myUserId = event.data.user.id.value

                event.data.guilds.forEachIndexed { i, guild ->
                    val me = event.data.mergedMembers.getOrNull(i)
                        ?.firstOrNull { it.id == myUserId }
                        ?: meIn(guild)
                    putGuild(guild, me)
                }
            }
        }

        gateway.onEvent<GuildCreateEvent> { event ->
            change { putGuild(event.data, meIn(event.data)) }
        }

        gateway.onEvent<GuildUpdateEvent> { event ->
            change { putGuild(event.data.copy(channels = null), me = null) }
        }

        gateway.onEvent<GuildDeleteEvent> { event ->
            change {
                guilds.remove(event.data.id.value)?.channels?.keys?.forEach { channelGuild.remove(it) }
            }
        }

        val onChannel: suspend (ApiChannel) -> Unit = { channel ->
            val guildId = channel.guildId?.value
            if (guildId != null) change {
                guilds[guildId]?.let { putChannel(guildId, it, channel) }
            }
        }
        gateway.onEvent<ChannelCreateEvent> { onChannel(it.data) }
        gateway.onEvent<ThreadCreateEvent> { onChannel(it.data) }
        gateway.onEvent<ThreadUpdateEvent> { onChannel(it.data) }
        gateway.onEvent<ThreadListSyncEvent> { event ->
            event.data.threads.forEach { onChannel(it.copy(guildId = event.data.guildId)) }
        }
        gateway.onEvent<ChannelUpdateEvent> { onChannel(it.data) }
        gateway.onEvent<ChannelDeleteEvent> { event ->
            val guildId = event.data.guildId?.value ?: return@onEvent
            change {
                guilds[guildId]?.channels?.remove(event.data.id.value)
                channelGuild.remove(event.data.id.value)
            }
        }

        gateway.onEvent<GuildRoleCreateEvent> { event ->
            change {
                guilds[event.data.guildId.value]?.rolePermissions
                    ?.put(event.data.role.id.value, event.data.role.permissions.value)
            }
        }
        gateway.onEvent<GuildRoleUpdateEvent> { event ->
            change {
                guilds[event.data.guildId.value]?.rolePermissions
                    ?.put(event.data.role.id.value, event.data.role.permissions.value)
            }
        }
        gateway.onEvent<GuildRoleDeleteEvent> { event ->
            change {
                guilds[event.data.guildId.value]?.rolePermissions?.remove(event.data.roleId.value)
            }
        }

        gateway.onEvent<GuildMemberUpdateEvent> { event ->
            if (event.data.user.id.value != myUserId) return@onEvent
            change {
                guilds[event.data.guildId.value]?.myRoles =
                    event.data.roles.mapTo(mutableSetOf()) { it.value }
            }
        }
    }

    private fun isoToSnowflake(iso: String): Long? = try {
        val ms = java.time.OffsetDateTime.parse(iso).toInstant().toEpochMilli()
        (ms - DISCORD_EPOCH_MS).coerceAtLeast(0) shl 22
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val DISCORD_EPOCH_MS = 1420070400000L
        val VIEW_CHANNEL = DomainPermission.VIEW_CHANNEL.flags
    }
}

/** Discord's permission calculation for one member in one channel, without any store state */
object PermissionMath {
    const val ALL = -1L // every bit set
    private val ADMINISTRATOR = DomainPermission.ADMINISTRATOR.flags
    private val VIEW_CHANNEL = DomainPermission.VIEW_CHANNEL.flags

    /**
     * @param rolePermissions role id -> permission bits; the guild id is @everyone
     * @param myRoles the member's roles, without @everyone
     * @param overwrites the channel's (for a thread: its parent's)
     */
    fun compute(
        guildId: Long,
        userId: Long?,
        ownerId: Long?,
        rolePermissions: Map<Long, Long>,
        myRoles: Set<Long>,
        overwrites: List<ApiPermissionOverwrite>,
    ): Long {
        if (userId != null && ownerId == userId) return ALL

        var base = rolePermissions[guildId] ?: 0L
        for (roleId in myRoles) {
            base = base or (rolePermissions[roleId] ?: 0L)
        }
        if (base and ADMINISTRATOR != 0L) return ALL

        var permissions = base
        overwrites.firstOrNull { it.type == 0 && it.id.value == guildId }?.let {
            permissions = (permissions and it.deny.value.inv()) or it.allow.value
        }

        var roleAllow = 0L
        var roleDeny = 0L
        for (overwrite in overwrites) {
            if (overwrite.type == 0 && overwrite.id.value in myRoles) {
                roleAllow = roleAllow or overwrite.allow.value
                roleDeny = roleDeny or overwrite.deny.value
            }
        }
        permissions = (permissions and roleDeny.inv()) or roleAllow

        overwrites.firstOrNull { it.type == 1 && it.id.value == userId }?.let {
            permissions = (permissions and it.deny.value.inv()) or it.allow.value
        }

        // Without VIEW_CHANNEL nothing else in the channel applies
        return if (permissions and VIEW_CHANNEL == 0L) 0L else permissions
    }
}
