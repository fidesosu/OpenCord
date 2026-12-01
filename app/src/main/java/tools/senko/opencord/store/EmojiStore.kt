package tools.senko.opencord.store

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.GuildCreateEvent
import tools.senko.opencord.gateway.event.GuildDeleteEvent
import tools.senko.opencord.gateway.event.GuildEmojisUpdateEvent
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.rest.models.emoji.ApiGuildEmoji
import tools.senko.opencord.rest.models.emoji.toDomain

/** Each guild's custom emoji, for the emoji picker and :name: autocomplete */
interface EmojiStore {
    /** guild id -> its emoji */
    val emojis: StateFlow<Map<Long, List<DomainGuildEmoji>>>
}

class EmojiStoreImpl(
    gateway: DiscordGateway,
) : EmojiStore {
    private val _emojis = MutableStateFlow<Map<Long, List<DomainGuildEmoji>>>(emptyMap())
    override val emojis = _emojis.asStateFlow()

    private fun List<ApiGuildEmoji>.usable() = filter { it.available }.map { it.toDomain() }

    init {
        gateway.onEvent<ReadyEvent> { event ->
            _emojis.value = event.data.guilds.associate { guild ->
                guild.id.value to guild.emojis.orEmpty().usable()
            }
        }
        gateway.onEvent<GuildCreateEvent> { event ->
            val emojis = event.data.emojis ?: return@onEvent
            _emojis.update { it + (event.data.id.value to emojis.usable()) }
        }
        gateway.onEvent<GuildEmojisUpdateEvent> { event ->
            _emojis.update { it + (event.data.guildId.value to event.data.emojis.usable()) }
        }
        gateway.onEvent<GuildDeleteEvent> { event ->
            // Unavailable means an outage; the guild comes back with GUILD_CREATE
            if (!event.data.unavailable) _emojis.update { it - event.data.id.value }
        }
    }
}
