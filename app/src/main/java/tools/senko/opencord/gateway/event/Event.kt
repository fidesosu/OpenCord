package tools.senko.opencord.gateway.event

import tools.senko.opencord.gateway.dto.*
import tools.senko.opencord.gateway.io.EventName
import tools.senko.opencord.rest.models.ApiChannel
import tools.senko.opencord.rest.models.ApiGuild
import tools.senko.opencord.rest.models.ApiGuildMemberChunk
import tools.senko.opencord.rest.models.message.ApiMessage
import tools.senko.opencord.rest.models.message.ApiMessagePartial
import tools.senko.opencord.rest.models.user.ApiUser
import tools.senko.opencord.rest.models.user.settings.ApiUserSettingsPartial
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

interface Event

class EventDeserializationStrategy(
    private val eventName: EventName
) : DeserializationStrategy<Event> {
    override val descriptor: SerialDescriptor
        get() = JsonElement.serializer().descriptor

    override fun deserialize(decoder: Decoder): Event {
        return when (eventName) {
            EventName.Ready -> {
                ReadyEvent(
                    data = decoder.decodeSerializableValue(Ready.serializer()),
                )
            }
            EventName.UserUpdate -> {
                UserUpdateEvent(
                    data = decoder.decodeSerializableValue(ApiUser.serializer()),
                )
            }
            EventName.GuildMemberChunk -> {
                GuildMemberChunkEvent(
                    data = decoder.decodeSerializableValue(ApiGuildMemberChunk.serializer()),
                )
            }
            EventName.GuildCreate -> {
                GuildCreateEvent(
                    data = decoder.decodeSerializableValue(ApiGuild.serializer()),
                )
            }
            EventName.GuildUpdate -> {
                GuildUpdateEvent(
                    data = decoder.decodeSerializableValue(ApiGuild.serializer()),
                )
            }
            EventName.GuildDelete -> {
                GuildDeleteEvent(
                    data = decoder.decodeSerializableValue(GuildDeleteData.serializer()),
                )
            }
            EventName.ChannelCreate -> {
                ChannelCreateEvent(
                    data = decoder.decodeSerializableValue(ApiChannel.serializer()),
                )
            }
            EventName.ChannelUpdate -> {
                ChannelUpdateEvent(
                    data = decoder.decodeSerializableValue(ApiChannel.serializer()),
                )
            }
            EventName.ChannelDelete -> {
                ChannelDeleteEvent(
                    data = decoder.decodeSerializableValue(ApiChannel.serializer()),
                )
            }
            EventName.MessageCreate -> {
                MessageCreateEvent(
                    data = decoder.decodeSerializableValue(ApiMessage.serializer()),
                )
            }
            EventName.MessageUpdate -> {
                MessageUpdateEvent(
                    data = decoder.decodeSerializableValue(ApiMessagePartial.serializer()),
                )
            }
            EventName.MessageDelete -> {
                MessageDeleteEvent(
                    data = decoder.decodeSerializableValue(MessageDeleteData.serializer()),
                )
            }
            EventName.MessageDeleteBulk -> {
                MessageDeleteBulkEvent(
                    data = decoder.decodeSerializableValue(MessageDeleteBulkData.serializer()),
                )
            }
            EventName.MessageAck -> {
                MessageAckEvent(
                    data = decoder.decodeSerializableValue(MessageAckData.serializer()),
                )
            }
            EventName.MessageReactionAdd -> {
                MessageReactionAddEvent(
                    data = decoder.decodeSerializableValue(MessageReactionAddData.serializer()),
                )
            }
            EventName.MessageReactionRemove -> {
                MessageReactionRemoveEvent(
                    data = decoder.decodeSerializableValue(MessageReactionRemoveData.serializer()),
                )
            }
            EventName.MessagePollVoteAdd, EventName.MessagePollVoteRemove -> {
                MessagePollVoteEvent(
                    data = decoder.decodeSerializableValue(MessagePollVoteData.serializer()),
                    added = eventName == EventName.MessagePollVoteAdd,
                )
            }
            EventName.MessageReactionRemoveEmoji -> {
                MessageReactionRemoveEmojiEvent(
                    data = decoder.decodeSerializableValue(MessageReactionRemoveEmojiData.serializer()),
                )
            }
            EventName.MessageReactionRemoveAll -> {
                MessageReactionRemoveAllEvent(
                    data = decoder.decodeSerializableValue(MessageReactionRemoveAllData.serializer()),
                )
            }
            EventName.SessionsReplace -> {
                SessionsReplaceEvent(
                    data = decoder.decodeSerializableValue(ListSerializer(SessionData.serializer())),
                )
            }
            EventName.UserSettingsUpdate -> {
                UserSettingsUpdateEvent(
                    data = decoder.decodeSerializableValue(ApiUserSettingsPartial.serializer()),
                )
            }
            EventName.GuildMemberListUpdate -> {
                GuildMemberListUpdateEvent(
                    data = decoder.decodeSerializableValue(JsonObject.serializer()),
                )
            }
            EventName.GuildEmojisUpdate -> GuildEmojisUpdateEvent(
                data = decoder.decodeSerializableValue(GuildEmojisUpdateData.serializer()),
            )
            EventName.GuildRoleCreate -> GuildRoleCreateEvent(
                data = decoder.decodeSerializableValue(GuildRoleData.serializer()),
            )
            EventName.GuildRoleUpdate -> GuildRoleUpdateEvent(
                data = decoder.decodeSerializableValue(GuildRoleData.serializer()),
            )
            EventName.GuildRoleDelete -> GuildRoleDeleteEvent(
                data = decoder.decodeSerializableValue(GuildRoleDeleteData.serializer()),
            )
            EventName.GuildMemberUpdate -> GuildMemberUpdateEvent(
                data = decoder.decodeSerializableValue(GuildMemberUpdateData.serializer()),
            )
            EventName.TypingStart -> TypingStartEvent(
                data = decoder.decodeSerializableValue(TypingStartData.serializer()),
            )
            EventName.ThreadCreate -> ThreadCreateEvent(
                data = decoder.decodeSerializableValue(ApiChannel.serializer()),
            )
            EventName.ThreadUpdate -> ThreadUpdateEvent(
                data = decoder.decodeSerializableValue(ApiChannel.serializer()),
            )
            EventName.ThreadDelete -> ThreadDeleteEvent(
                data = decoder.decodeSerializableValue(ApiChannel.serializer()),
            )
            EventName.ThreadListSync -> ThreadListSyncEvent(
                data = decoder.decodeSerializableValue(ThreadListSyncData.serializer()),
            )
            EventName.PresenceUpdate -> PresenceUpdateEvent(
                data = decoder.decodeSerializableValue(ApiPresence.serializer()),
            )
            EventName.RelationshipAdd -> RelationshipAddEvent(
                data = decoder.decodeSerializableValue(ApiRelationship.serializer()),
            )
            EventName.RelationshipRemove -> RelationshipRemoveEvent(
                data = decoder.decodeSerializableValue(ApiRelationship.serializer()),
            )
            EventName.RelationshipUpdate -> RelationshipUpdateEvent(
                data = decoder.decodeSerializableValue(ApiRelationship.serializer()),
            )
            EventName.UserGuildSettingsUpdate -> UserGuildSettingsUpdateEvent(
                data = decoder.decodeSerializableValue(JsonElement.serializer()),
            )
            EventName.InteractionCreate, EventName.InteractionSuccess, EventName.InteractionFailure ->
                InteractionStateEvent(
                    data = decoder.decodeSerializableValue(InteractionStateData.serializer()),
                    kind = when (eventName) {
                        EventName.InteractionCreate -> InteractionStateEvent.Kind.Created
                        EventName.InteractionSuccess -> InteractionStateEvent.Kind.Succeeded
                        else -> InteractionStateEvent.Kind.Failed
                    },
                )
            EventName.InteractionModalCreate -> InteractionModalCreateEvent(
                data = decoder.decodeSerializableValue(InteractionModalData.serializer()),
            )
            EventName.ApplicationCommandAutocompleteResponse -> AutocompleteResponseEvent(
                data = decoder.decodeSerializableValue(AutocompleteResponseData.serializer()),
            )
            else -> throw IllegalArgumentException("Unknown event $eventName")
        }
    }
}
