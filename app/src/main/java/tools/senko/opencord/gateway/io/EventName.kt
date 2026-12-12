package tools.senko.opencord.gateway.io

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(EventName.Serializer::class)
enum class EventName(val eventName: String) {
    /** Any event this client doesn't handle (yet) */
    Unknown(""),
    Ready("READY"),
    Resumed("RESUMED"),
    UserUpdate("USER_UPDATE"),
    GuildCreate("GUILD_CREATE"),
    GuildUpdate("GUILD_UPDATE"),
    GuildDelete("GUILD_DELETE"),
    GuildEmojisUpdate("GUILD_EMOJIS_UPDATE"),
    ChannelCreate("CHANNEL_CREATE"),
    ChannelUpdate("CHANNEL_UPDATE"),
    ChannelDelete("CHANNEL_DELETE"),
    MessageCreate("MESSAGE_CREATE"),
    MessageUpdate("MESSAGE_UPDATE"),
    MessageDelete("MESSAGE_DELETE"),
    MessageDeleteBulk("MESSAGE_DELETE_BULK"),
    MessageAck("MESSAGE_ACK"),
    MessageReactionAdd("MESSAGE_REACTION_ADD"),
    MessageReactionRemove("MESSAGE_REACTION_REMOVE"),
    MessageReactionRemoveAll("MESSAGE_REACTION_REMOVE_ALL"),
    MessageReactionRemoveEmoji("MESSAGE_REACTION_REMOVE_EMOJI"),
    MessagePollVoteAdd("MESSAGE_POLL_VOTE_ADD"),
    MessagePollVoteRemove("MESSAGE_POLL_VOTE_REMOVE"),
    SessionsReplace("SESSIONS_REPLACE"),
    GuildMemberChunk("GUILD_MEMBER_CHUNK"),
    GuildMemberListUpdate("GUILD_MEMBER_LIST_UPDATE"),
    UserSettingsUpdate("USER_SETTINGS_UPDATE"),
    GuildRoleCreate("GUILD_ROLE_CREATE"),
    GuildRoleUpdate("GUILD_ROLE_UPDATE"),
    GuildRoleDelete("GUILD_ROLE_DELETE"),
    GuildMemberUpdate("GUILD_MEMBER_UPDATE"),
    TypingStart("TYPING_START"),
    ThreadCreate("THREAD_CREATE"),
    ThreadUpdate("THREAD_UPDATE"),
    ThreadDelete("THREAD_DELETE"),
    ThreadListSync("THREAD_LIST_SYNC"),
    PresenceUpdate("PRESENCE_UPDATE"),
    RelationshipAdd("RELATIONSHIP_ADD"),
    RelationshipRemove("RELATIONSHIP_REMOVE"),
    RelationshipUpdate("RELATIONSHIP_UPDATE"),
    UserGuildSettingsUpdate("USER_GUILD_SETTINGS_UPDATE"),
    InteractionCreate("INTERACTION_CREATE"),
    InteractionSuccess("INTERACTION_SUCCESS"),
    InteractionFailure("INTERACTION_FAILURE"),
    InteractionModalCreate("INTERACTION_MODAL_CREATE"),
    ApplicationCommandAutocompleteResponse("APPLICATION_COMMAND_AUTOCOMPLETE_RESPONSE");
    // PRESENCE_UPDATE and USER_SETTINGS_PROTO_UPDATE aren't handled yet; leaving them out
    // maps them to Unknown, which is skipped before decoding

    companion object Serializer : KSerializer<EventName> {
        override val descriptor: SerialDescriptor
            get() = PrimitiveSerialDescriptor("Event", PrimitiveKind.STRING)

        override fun deserialize(decoder: Decoder): EventName {
            val event = decoder.decodeString()
            return fromValue(event) ?: Unknown
        }

        override fun serialize(encoder: Encoder, value: EventName) {
            encoder.encodeString(value.eventName)
        }
    }
}

private val eventNameByValue = EventName.entries.associateBy { it.eventName }

fun EventName.Serializer.fromValue(value: String): EventName? = eventNameByValue[value]
