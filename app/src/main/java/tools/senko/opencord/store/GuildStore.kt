package tools.senko.opencord.store

import tools.senko.opencord.db.database.CacheDatabase
import tools.senko.opencord.db.entity.guild.toEntity
import tools.senko.opencord.domain.guild.DomainGuild
import tools.senko.opencord.domain.guild.toDomain
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.GuildCreateEvent
import tools.senko.opencord.gateway.event.GuildDeleteEvent
import tools.senko.opencord.gateway.event.GuildUpdateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.onEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext

typealias GuildEvent = Event<DomainGuild, DomainGuild, Long>

interface GuildStore {
    fun observeGuild(guildId: Long): Flow<GuildEvent>
    fun observeGuilds(): Flow<GuildEvent>

    suspend fun fetchGuild(guildId: Long): DomainGuild?
    suspend fun fetchGuilds(): List<DomainGuild>
}

class GuildStoreImpl(
    gateway: DiscordGateway,
    private val cache: CacheDatabase,
) : GuildStore {
    private val events = MutableSharedFlow<GuildEvent>()

    override fun observeGuild(guildId: Long): Flow<GuildEvent> {
        return events.filter { event ->
            event.fold(
                onAdd = { it.id == guildId },
                onUpdate = { it.id == guildId },
                onDelete = { it == guildId },
            )
        }
    }

    override fun observeGuilds() = events

    override suspend fun fetchGuild(guildId: Long): DomainGuild? {
        return withContext(Dispatchers.IO) {
            cache.guilds().getGuild(guildId)?.toDomain()
        }
    }

    override suspend fun fetchGuilds(): List<DomainGuild> {
        return withContext(Dispatchers.IO) {
            cache.guilds().getGuilds().map { it.toDomain() }
        }
    }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            val guilds = event.data.guilds.map { it.toEntity() }

            // Servers left or kicked from while disconnected aren't in READY at all
            val current = guilds.mapTo(HashSet()) { it.id }
            val gone = cache.guilds().getGuilds().map { it.id }.filter { it !in current }
            for (guildId in gone) {
                events.emit(GuildEvent.Delete(guildId))
            }

            for (guild in guilds) {
                events.emit(GuildEvent.Add(guild.toDomain()))
            }

            cache.guilds().replaceAllGuilds(guilds)
            if (gone.isNotEmpty()) {
                cache.runInTransaction {
                    for (guildId in gone) cache.channels().deleteChannelsByGuild(guildId)
                }
            }
        }

        gateway.onEvent<GuildCreateEvent> {
            events.emit(GuildEvent.Add(it.data.toDomain()))
            cache.guilds().insertGuild(it.data.toEntity())
        }

        gateway.onEvent<GuildUpdateEvent> {
            events.emit(GuildEvent.Update(it.data.toDomain()))
            cache.guilds().insertGuild(it.data.toEntity())
        }

        gateway.onEvent<GuildDeleteEvent> {
            val guildId = it.data.id.value

            events.emit(GuildEvent.Delete(guildId))

            cache.runInTransaction {
                cache.guilds().deleteGuild(guildId)
                cache.channels().deleteChannelsByGuild(guildId)
            }
        }
    }
}
