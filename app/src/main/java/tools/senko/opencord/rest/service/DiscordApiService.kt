package tools.senko.opencord.rest.service

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

import io.ktor.client.call.body
import tools.senko.opencord.rest.body.AttachmentUploadsResponse
import tools.senko.opencord.rest.body.AttachmentUploadsBody
import tools.senko.opencord.rest.body.AttachmentUploadSlot
import tools.senko.opencord.rest.body.AttachmentUploadFile
import tools.senko.opencord.rest.body.MessageEditBody

import tools.senko.opencord.rest.body.AckBody
import tools.senko.opencord.rest.body.AckBulkBody
import tools.senko.opencord.rest.body.AckBulkEntry
import tools.senko.opencord.rest.body.LogoutBody
import tools.senko.opencord.rest.body.CreateThreadBody
import tools.senko.opencord.rest.body.RelationshipBody
import tools.senko.opencord.rest.body.FriendRequestBody
import tools.senko.opencord.rest.body.OpenDmBody
import tools.senko.opencord.rest.models.user.ApiUserProfile
import tools.senko.opencord.rest.models.ApiChannel
import tools.senko.opencord.rest.models.ApiThreadSearchResult

import tools.senko.opencord.BuildConfig
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji
import tools.senko.opencord.domain.emoji.DomainUnknownEmoji
import tools.senko.opencord.rest.body.MessageBody
import tools.senko.opencord.rest.models.message.ApiMessage
import tools.senko.opencord.rest.models.user.settings.ApiUserSettings
import tools.senko.opencord.rest.models.user.settings.ApiUserSettingsPartial
import tools.senko.opencord.util.queryParameters
import tools.senko.opencord.domain.search.SearchQuery
import tools.senko.opencord.rest.models.ApiMessageSearchResult
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.utils.io.charsets.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import kotlin.text.Charsets

interface DiscordApiService {
    suspend fun getChannelPins(channelId: Long): List<ApiMessage>
    suspend fun getChannelMessages(
        channelId: Long,
        limit: Long = 50,
        before: Long? = null,
        around: Long? = null,
        after: Long? = null,
    ): List<ApiMessage>

    suspend fun postChannelMessage(channelId: Long, body: MessageBody)
    suspend fun deleteChannelMessage(channelId: Long, messageId: Long, reason: String? = null)
    suspend fun editChannelMessage(channelId: Long, messageId: Long, content: String)
    suspend fun pinMessage(channelId: Long, messageId: Long)
    suspend fun unpinMessage(channelId: Long, messageId: Long)

    suspend fun updateUserSettings(settings: ApiUserSettingsPartial): ApiUserSettings

    /**
     * Changes the user's notification settings for a guild, or the DMs when [guildId] is null.
     * Returns the guild's whole settings entry, like USER_GUILD_SETTINGS_UPDATE.
     */
    suspend fun updateGuildSettings(guildId: Long?, body: JsonObject): JsonElement
    suspend fun startTyping(channelId: Long)

    /** Marks [channelId] read up to [messageId] */
    suspend fun ackMessage(channelId: Long, messageId: Long)

    /** Moves the read marker back to [messageId] ("Mark unread") */
    suspend fun ackManual(channelId: Long, messageId: Long, mentionCount: Int)

    /** Marks channels read up to the given messages, at once (channel id to message id) */
    suspend fun ackBulk(readUpTo: Map<Long, Long>)

    /** Gets a signed upload URL for each file, to upload them before sending a message */
    suspend fun requestAttachmentUploads(channelId: Long, files: List<AttachmentUploadFile>): List<AttachmentUploadSlot>

    /** Ends this session's token on Discord's side, like the official client does on logout */
    suspend fun logout()

    suspend fun addMeReaction(channelId: Long, messageId: Long, emoji: DomainEmoji)
    suspend fun removeMeReaction(channelId: Long, messageId: Long, emoji: DomainEmoji)

    suspend fun getUserMentions(
        includeRoles: Boolean,
        includeEveryone: Boolean,
        guildId: Long? = null,
        beforeId: Long? = null,
    ): List<ApiMessage>

    suspend fun getChannel(channelId: Long): ApiChannel

    /** The user's DMs and group DMs, with their last message ids (for checking without the gateway) */
    suspend fun getPrivateChannels(): List<ApiChannel>

    /** Sets the user's vote in a poll (an empty list takes it back) */
    suspend fun votePoll(channelId: Long, messageId: Long, answerIds: List<Int>)

    suspend fun getInvite(code: String): tools.senko.opencord.rest.models.ApiInvite

    /** Joins the guild (or group DM) an invite is for */
    suspend fun joinInvite(code: String)

    /** A new invite to [channelId]; [maxAgeSeconds] 0 never expires */
    suspend fun createInvite(channelId: Long, maxAgeSeconds: Int): tools.senko.opencord.rest.models.ApiInvite

    suspend fun leaveGuild(guildId: Long)

    /** Closes a DM (it comes back with the next message), or leaves a group DM */
    suspend fun closeDm(channelId: Long)

    /** The users who reacted with [emoji] (the first 100) */
    suspend fun getReactionUsers(channelId: Long, messageId: Long, emoji: DomainEmoji): List<tools.senko.opencord.rest.models.user.ApiUser>

    /** Starts a thread on [messageId]; the thread gets the message's id */
    suspend fun createThreadFromMessage(channelId: Long, messageId: Long, name: String): ApiChannel

    /** Starts a thread without a message (forum posts need [message]) */
    suspend fun createThread(channelId: Long, body: CreateThreadBody): ApiChannel

    /** A channel's threads (or a forum's posts), newest activity first */
    suspend fun searchThreads(channelId: Long, archived: Boolean, offset: Int = 0): ApiThreadSearchResult

    /** Searches a guild's messages ([guildId]) or a DM's ([channelId] when [guildId] is null) */
    suspend fun searchMessages(guildId: Long?, channelId: Long, query: SearchQuery, offset: Int = 0): ApiMessageSearchResult

    /** Accepts a request or sends one ([type] null), or blocks (2) */
    suspend fun putRelationship(userId: Long, type: Int?)
    suspend fun deleteRelationship(userId: Long)
    suspend fun sendFriendRequest(username: String)

    suspend fun getUserProfile(userId: Long, guildId: Long?): ApiUserProfile

    /** Opens (or finds) the DM with a user */
    suspend fun openDm(userId: Long): ApiChannel

    suspend fun joinThread(threadId: Long)
    suspend fun leaveThread(threadId: Long)

    /**
     * Sends an interaction (a command, a component press, a modal submit or an autocomplete
     * request). Discord answers with 204; what the bot does comes through the gateway.
     */
    suspend fun createInteraction(payload: JsonObject)

    /** The slash commands usable in a server ([guildId]), or in a DM ([channelId]) when it's null */
    suspend fun getApplicationCommandIndex(guildId: Long?, channelId: Long): tools.senko.opencord.rest.models.command.ApiCommandIndex
}

class DiscordApiServiceImpl(
    private val client: HttpClient,
) : DiscordApiService {
    private val HttpHeaders.AuditLog
        get() = "X-Audit-Log-Reason"

    override suspend fun getChannelMessages(
        channelId: Long,
        limit: Long,
        before: Long?,
        around: Long?,
        after: Long?,
    ): List<ApiMessage> {
        return withContext(Dispatchers.IO) {
            val url = getChannelMessagesUrl(
                channelId = channelId,
                limit = limit,
                before = before,
                around = around,
                after = after,
            )

            client.get(url).body()
        }
    }

    override suspend fun getChannelPins(channelId: Long): List<ApiMessage> {
        return withContext(Dispatchers.IO) {
            val url = getChannelPinsUrl(channelId)
            client.get(url).body()
        }
    }

    override suspend fun postChannelMessage(channelId: Long, body: MessageBody) {
        withContext(Dispatchers.IO) {
            val url = getChannelMessagesUrl(channelId)
            client.post(url) {
                setBody(body)
            }.expectSuccess()
        }
    }

    override suspend fun editChannelMessage(channelId: Long, messageId: Long, content: String) {
        withContext(Dispatchers.IO) {
            client.patch(getChannelMessageUrl(channelId, messageId)) {
                setBody(MessageEditBody(content))
            }.expectSuccess()
        }
    }

    override suspend fun pinMessage(channelId: Long, messageId: Long) {
        withContext(Dispatchers.IO) {
            client.put("${getChannelPinsUrl(channelId)}/$messageId").expectSuccess()
        }
    }

    override suspend fun unpinMessage(channelId: Long, messageId: Long) {
        withContext(Dispatchers.IO) {
            client.delete("${getChannelPinsUrl(channelId)}/$messageId").expectSuccess()
        }
    }

    override suspend fun deleteChannelMessage(channelId: Long, messageId: Long, reason: String?) {
        withContext(Dispatchers.IO) {
            client.delete(getChannelMessageUrl(channelId, messageId)) {
                if (reason != null) {
                    header(
                        HttpHeaders.AuditLog,
                        URLEncoder.encode(reason.take(512), Charsets.UTF_8.name),
                    )
                }
            }.expectSuccess()
        }
    }

    override suspend fun updateUserSettings(settings: ApiUserSettingsPartial): ApiUserSettings {
        return withContext(Dispatchers.IO) {
            client.patch(getUserSettingsUrl()) {
                setBody(settings)
            }.body()
        }
    }

    override suspend fun updateGuildSettings(guildId: Long?, body: JsonObject): JsonElement {
        return withContext(Dispatchers.IO) {
            val response = client.patch("$BASE/users/@me/guilds/${guildId ?: "@me"}/settings") {
                setBody(body)
            }
            response.expectSuccess()
            response.body()
        }
    }

    override suspend fun logout() {
        withContext(Dispatchers.IO) {
            client.post("$BASE/auth/logout") {
                setBody(LogoutBody())
            }
        }
    }

    override suspend fun startTyping(channelId: Long) {
        withContext(Dispatchers.IO) {
            val url = getTypingUrl(channelId)
            client.post(url)
        }
    }

    override suspend fun requestAttachmentUploads(
        channelId: Long,
        files: List<AttachmentUploadFile>,
    ): List<AttachmentUploadSlot> {
        return withContext(Dispatchers.IO) {
            val response = client.post("${getChannelUrl(channelId)}/attachments") {
                setBody(AttachmentUploadsBody(files))
            }
            response.expectSuccess()
            response.body<AttachmentUploadsResponse>().attachments
        }
    }

    override suspend fun ackMessage(channelId: Long, messageId: Long) {
        withContext(Dispatchers.IO) {
            client.post("${getChannelMessageUrl(channelId, messageId)}/ack") {
                setBody(AckBody.now())
            }
        }
    }

    override suspend fun ackManual(channelId: Long, messageId: Long, mentionCount: Int) {
        withContext(Dispatchers.IO) {
            client.post("${getChannelMessageUrl(channelId, messageId)}/ack") {
                setBody(AckBody.now().copy(manual = true, mentionCount = mentionCount))
            }.expectSuccess()
        }
    }

    override suspend fun ackBulk(readUpTo: Map<Long, Long>) {
        if (readUpTo.isEmpty()) return
        withContext(Dispatchers.IO) {
            // Discord takes at most 100 at a time
            for (chunk in readUpTo.entries.chunked(100)) {
                client.post("$BASE/read-states/ack-bulk") {
                    setBody(AckBulkBody(chunk.map { AckBulkEntry(it.key.toString(), it.value.toString()) }))
                }.expectSuccess()
            }
        }
    }

    override suspend fun addMeReaction(channelId: Long, messageId: Long, emoji: DomainEmoji) {
        withContext(Dispatchers.IO) {
            val url = getModifyReactionUrl(channelId, messageId, emoji, "@me")
            client.put(url).expectSuccess()
        }
    }

    override suspend fun removeMeReaction(channelId: Long, messageId: Long, emoji: DomainEmoji) {
        withContext(Dispatchers.IO) {
            val url = getModifyReactionUrl(channelId, messageId, emoji, "@me")
            client.delete(url).expectSuccess()
        }
    }

    override suspend fun getUserMentions(
        includeRoles: Boolean,
        includeEveryone: Boolean,
        guildId: Long?,
        beforeId: Long?,
    ): List<ApiMessage> {
        return withContext(Dispatchers.IO) {
            client.get(getUserMentionsUrl(includeRoles, includeEveryone, guildId, beforeId))
                .body()
        }
    }

    override suspend fun getReactionUsers(channelId: Long, messageId: Long, emoji: DomainEmoji): List<tools.senko.opencord.rest.models.user.ApiUser> {
        return withContext(Dispatchers.IO) {
            // The same path as removing one's own reaction, without the user part
            val url = getModifyReactionUrl(channelId, messageId, emoji, "").removeSuffix("/") + "?limit=100"
            val response = client.get(url)
            response.expectSuccess()
            response.body()
        }
    }

    override suspend fun getInvite(code: String): tools.senko.opencord.rest.models.ApiInvite {
        return withContext(Dispatchers.IO) {
            val response = client.get("$BASE/invites/$code?with_counts=true")
            response.expectSuccess()
            response.body()
        }
    }

    override suspend fun joinInvite(code: String) {
        withContext(Dispatchers.IO) {
            client.post("$BASE/invites/$code") {
                setBody(kotlinx.serialization.json.JsonObject(emptyMap()))
            }.expectSuccess()
        }
    }

    override suspend fun createInvite(channelId: Long, maxAgeSeconds: Int): tools.senko.opencord.rest.models.ApiInvite {
        return withContext(Dispatchers.IO) {
            val response = client.post("${getChannelUrl(channelId)}/invites") {
                setBody(
                    kotlinx.serialization.json.buildJsonObject {
                        put("max_age", kotlinx.serialization.json.JsonPrimitive(maxAgeSeconds))
                        put("max_uses", kotlinx.serialization.json.JsonPrimitive(0))
                        put("temporary", kotlinx.serialization.json.JsonPrimitive(false))
                    },
                )
            }
            response.expectSuccess()
            response.body()
        }
    }

    override suspend fun leaveGuild(guildId: Long) {
        withContext(Dispatchers.IO) {
            client.delete("$BASE/users/@me/guilds/$guildId") {
                setBody(
                    kotlinx.serialization.json.buildJsonObject {
                        put("lurking", kotlinx.serialization.json.JsonPrimitive(false))
                    },
                )
            }.expectSuccess()
        }
    }

    override suspend fun closeDm(channelId: Long) {
        withContext(Dispatchers.IO) {
            client.delete(getChannelUrl(channelId)).expectSuccess()
        }
    }

    override suspend fun votePoll(channelId: Long, messageId: Long, answerIds: List<Int>) {
        withContext(Dispatchers.IO) {
            client.put("${getChannelUrl(channelId)}/polls/$messageId/answers/@me") {
                setBody(
                    kotlinx.serialization.json.buildJsonObject {
                        put("answer_ids", kotlinx.serialization.json.JsonArray(answerIds.map { kotlinx.serialization.json.JsonPrimitive(it.toString()) }))
                    },
                )
            }.expectSuccess()
        }
    }

    override suspend fun getPrivateChannels(): List<ApiChannel> {
        return withContext(Dispatchers.IO) {
            val response = client.get("$BASE/users/@me/channels")
            response.expectSuccess()
            response.body()
        }
    }

    override suspend fun getChannel(channelId: Long): ApiChannel {
        return withContext(Dispatchers.IO) {
            val response = client.get(getChannelUrl(channelId))
            response.expectSuccess()
            response.body()
        }
    }

    override suspend fun createThreadFromMessage(channelId: Long, messageId: Long, name: String): ApiChannel {
        return withContext(Dispatchers.IO) {
            val response = client.post("${getChannelMessageUrl(channelId, messageId)}/threads") {
                setBody(CreateThreadBody(name = name))
            }
            response.expectSuccess()
            response.body()
        }
    }

    override suspend fun createThread(channelId: Long, body: CreateThreadBody): ApiChannel {
        return withContext(Dispatchers.IO) {
            val response = client.post("${getChannelUrl(channelId)}/threads") {
                setBody(body)
            }
            response.expectSuccess()
            response.body()
        }
    }

    override suspend fun searchThreads(channelId: Long, archived: Boolean, offset: Int): ApiThreadSearchResult {
        return withContext(Dispatchers.IO) {
            val url = "${getChannelUrl(channelId)}/threads/search" + queryParameters {
                append("archived", archived.toString())
                append("sort_by", "last_message_time")
                append("sort_order", "desc")
                append("limit", "25")
                append("offset", offset.toString())
            }
            getIndexed(url).body()
        }
    }

    override suspend fun searchMessages(guildId: Long?, channelId: Long, query: SearchQuery, offset: Int): ApiMessageSearchResult {
        return withContext(Dispatchers.IO) {
            val base = if (guildId != null) "$BASE/guilds/$guildId" else getChannelUrl(channelId)
            val url = "$base/messages/search" + queryParameters {
                for ((name, value) in query.parameters(offset)) append(name, value)
            }
            getIndexed(url).body()
        }
    }

    /**
     * Search endpoints answer 202 ("index not yet available") while Discord builds the
     * channel's index, the first time it's searched; waits as asked and tries again.
     */
    private suspend fun getIndexed(url: String): io.ktor.client.statement.HttpResponse {
        repeat(INDEX_RETRIES) {
            val response = client.get(url)
            if (response.status != HttpStatusCode.Accepted) {
                response.expectSuccess()
                return response
            }
            val retryAfter = response.body<IndexNotReady>().retryAfter.coerceIn(1.0, 15.0)
            delay((retryAfter * 1000).toLong())
        }
        throw IllegalStateException("Discord's search index for $url isn't ready")
    }

    @Serializable
    private data class IndexNotReady(
        @SerialName("retry_after")
        val retryAfter: Double = 5.0,
    )

    override suspend fun putRelationship(userId: Long, type: Int?) {
        withContext(Dispatchers.IO) {
            client.put("$BASE/users/@me/relationships/$userId") {
                setBody(RelationshipBody(type))
            }.expectSuccess()
        }
    }

    override suspend fun deleteRelationship(userId: Long) {
        withContext(Dispatchers.IO) {
            client.delete("$BASE/users/@me/relationships/$userId").expectSuccess()
        }
    }

    override suspend fun sendFriendRequest(username: String) {
        withContext(Dispatchers.IO) {
            client.post("$BASE/users/@me/relationships") {
                setBody(FriendRequestBody(username))
            }.expectSuccess()
        }
    }

    override suspend fun getUserProfile(userId: Long, guildId: Long?): ApiUserProfile {
        return withContext(Dispatchers.IO) {
            val url = "$BASE/users/$userId/profile" + queryParameters {
                append("with_mutual_guilds", "true")
                append("with_mutual_friends_count", "true")
                guildId?.let { append("guild_id", it.toString()) }
            }
            val response = client.get(url)
            response.expectSuccess()
            response.body()
        }
    }

    override suspend fun openDm(userId: Long): ApiChannel {
        return withContext(Dispatchers.IO) {
            val response = client.post("$BASE/users/@me/channels") {
                setBody(OpenDmBody(listOf(userId.toString())))
            }
            response.expectSuccess()
            response.body()
        }
    }

    override suspend fun joinThread(threadId: Long) {
        withContext(Dispatchers.IO) {
            client.put("${getChannelUrl(threadId)}/thread-members/@me").expectSuccess()
        }
    }

    override suspend fun leaveThread(threadId: Long) {
        withContext(Dispatchers.IO) {
            client.delete("${getChannelUrl(threadId)}/thread-members/@me").expectSuccess()
        }
    }

    override suspend fun createInteraction(payload: JsonObject) {
        withContext(Dispatchers.IO) {
            // Discord's clients send interactions as a form with the JSON in payload_json.
            // The content type is set here too, because the client's default (JSON) would win.
            val content = io.ktor.client.request.forms.MultiPartFormDataContent(
                parts = io.ktor.client.request.forms.formData { append("payload_json", payload.toString()) },
                boundary = "----OpenCordFormBoundary" + payload["nonce"].toString().filter { it.isDigit() },
            )
            client.post("$BASE/interactions") {
                contentType(content.contentType)
                setBody(content)
            }.expectSuccess()
        }
    }

    override suspend fun getApplicationCommandIndex(guildId: Long?, channelId: Long): tools.senko.opencord.rest.models.command.ApiCommandIndex {
        return withContext(Dispatchers.IO) {
            val url = if (guildId != null) "$BASE/guilds/$guildId/application-command-index"
            else "${getChannelUrl(channelId)}/application-command-index"
            val response = client.get(url)
            response.expectSuccess()
            response.body()
        }
    }

    /** The client doesn't throw on error statuses by itself; actions the user takes should */
    private fun io.ktor.client.statement.HttpResponse.expectSuccess() {
        if (!status.isSuccess()) {
            throw IllegalStateException("Discord returned ${status.value} for ${call.request.url.encodedPath}")
        }
    }

    private companion object {
        const val BASE = BuildConfig.URL_API
        const val INDEX_RETRIES = 4

        fun getChannelUrl(channelId: Long): String {
            return "$BASE/channels/$channelId"
        }

        fun getChannelMessagesUrl(
            channelId: Long,
            limit: Long? = null,
            before: Long? = null,
            around: Long? = null,
            after: Long? = null,
        ): String {
            return getChannelUrl(channelId) + "/messages" + queryParameters {
                before?.let { append("before", it.toString()) }
                around?.let { append("around", it.toString()) }
                after?.let { append("after", it.toString()) }
                limit?.let { append("limit", limit.toString()) }
            }
        }

        fun getChannelMessageUrl(
            channelId: Long,
            messageId: Long,
        ): String {
            return "${getChannelUrl(channelId)}/messages/$messageId"
        }

        fun getChannelPinsUrl(channelId: Long): String {
            val channelUrl = getChannelUrl(channelId)
            return "$channelUrl/pins"
        }

        fun getUserSettingsUrl(): String {
            return "$BASE/users/@me/settings"
        }

        fun getTypingUrl(channelId: Long): String {
            val channelUrl = getChannelUrl(channelId)
            return "$channelUrl/typing"
        }

        fun getModifyReactionUrl(
            channelId: Long,
            messageId: Long,
            emoji: DomainEmoji,
            user: String,
        ): String {
            val emojiId = when (emoji) {
                is DomainUnicodeEmoji -> emoji.emoji
                is DomainGuildEmoji -> "${emoji.name}:${emoji.id}"
                is DomainUnknownEmoji -> error("cannot remove an unknown emoji")
            }
            return "${getChannelUrl(channelId)}/messages/$messageId/reactions/$emojiId/$user"
        }

        fun getUserMentionsUrl(
            includeRoles: Boolean,
            includeEveryone: Boolean,
            guildId: Long? = null,
            beforeId: Long? = null,
        ): String {
            return "$BASE/users/@me/mentions?limit=25" +
                    "&roles=$includeRoles" +
                    "&everyone=$includeEveryone" +
                    "&guild_id=${guildId ?: 0}" +
                    (beforeId?.let { "&before=$beforeId" } ?: "")
        }
    }
}
