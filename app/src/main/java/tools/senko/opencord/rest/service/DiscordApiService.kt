package tools.senko.opencord.rest.service

import io.ktor.client.call.body
import tools.senko.opencord.rest.body.AttachmentUploadsResponse
import tools.senko.opencord.rest.body.AttachmentUploadsBody
import tools.senko.opencord.rest.body.AttachmentUploadSlot
import tools.senko.opencord.rest.body.AttachmentUploadFile
import tools.senko.opencord.rest.body.MessageEditBody

import tools.senko.opencord.rest.body.AckBody
import tools.senko.opencord.rest.body.LogoutBody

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
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.utils.io.charsets.*
import kotlinx.coroutines.Dispatchers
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
    suspend fun startTyping(channelId: Long)

    /** Marks [channelId] read up to [messageId] */
    suspend fun ackMessage(channelId: Long, messageId: Long)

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

    override suspend fun addMeReaction(channelId: Long, messageId: Long, emoji: DomainEmoji) {
        withContext(Dispatchers.IO) {
            val url = getModifyReactionUrl(channelId, messageId, emoji, "@me")
            client.put(url)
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

    /** The client doesn't throw on error statuses by itself; actions the user takes should */
    private fun io.ktor.client.statement.HttpResponse.expectSuccess() {
        if (!status.isSuccess()) {
            throw IllegalStateException("Discord returned ${status.value} for ${call.request.url.encodedPath}")
        }
    }

    private companion object {
        const val BASE = BuildConfig.URL_API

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
