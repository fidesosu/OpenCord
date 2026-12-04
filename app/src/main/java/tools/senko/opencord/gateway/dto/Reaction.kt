package tools.senko.opencord.gateway.dto

import tools.senko.opencord.rest.models.ApiSnowflake
import tools.senko.opencord.rest.models.emoji.ApiEmoji
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MessageReactionAddData(
    @SerialName("user_id")
    val userId: ApiSnowflake,

    @SerialName("channel_id")
    val channelId: ApiSnowflake,

    @SerialName("message_id")
    val messageId: ApiSnowflake,

    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,

    @SerialName("emoji")
    val emoji: ApiEmoji,

//    @SerialName("member")
//    val member: ApiGuildMember? = null,
)

@Serializable
data class MessageReactionRemoveData(
    @SerialName("user_id")
    val userId: ApiSnowflake,

    @SerialName("channel_id")
    val channelId: ApiSnowflake,

    @SerialName("message_id")
    val messageId: ApiSnowflake,

    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,

    @SerialName("emoji")
    val emoji: ApiEmoji,
)

/** Someone voted for an answer of a poll (MESSAGE_POLL_VOTE_ADD), or took the vote back (REMOVE) */
@Serializable
data class MessagePollVoteData(
    @SerialName("user_id")
    val userId: ApiSnowflake,

    @SerialName("channel_id")
    val channelId: ApiSnowflake,

    @SerialName("message_id")
    val messageId: ApiSnowflake,

    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,

    @SerialName("answer_id")
    val answerId: Int,
)

/** Every reaction with one emoji removed from a message (by a moderator) */
@Serializable
data class MessageReactionRemoveEmojiData(
    @SerialName("message_id")
    val messageId: ApiSnowflake,

    @SerialName("channel_id")
    val channelId: ApiSnowflake,

    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,

    @SerialName("emoji")
    val emoji: ApiEmoji,
)

@Serializable
data class MessageReactionRemoveAllData(
    @SerialName("message_id")
    val messageId: ApiSnowflake,

    @SerialName("channel_id")
    val channelId: ApiSnowflake,

    @SerialName("guild_id")
    val guildId: ApiSnowflake? = null,
)
