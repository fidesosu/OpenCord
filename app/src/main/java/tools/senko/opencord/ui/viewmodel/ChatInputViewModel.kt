package tools.senko.opencord.ui.viewmodel

import tools.senko.opencord.store.MemberListStore
import tools.senko.opencord.store.MemberListRow
import tools.senko.opencord.store.ChannelStore
import tools.senko.opencord.store.PrivateChannelStore
import tools.senko.opencord.store.EmojiStore
import tools.senko.opencord.manager.EmojiFrecency
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.domain.emoji.DomainGuildEmoji
import tools.senko.opencord.domain.emoji.DomainUnicodeEmoji
import tools.senko.opencord.store.RelationshipStore
import tools.senko.opencord.store.DomainRelationship
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.GuildMemberChunkEvent
import tools.senko.opencord.domain.user.toDomain
import tools.senko.opencord.domain.channel.DomainTextChannel
import tools.senko.opencord.domain.channel.DomainAnnouncementChannel
import tools.senko.opencord.domain.channel.DomainForumChannel
import tools.senko.opencord.domain.channel.DomainVoiceChannel
import tools.senko.opencord.domain.channel.DomainThreadChannel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import tools.senko.opencord.util.Logger
import tools.senko.opencord.manager.PendingAttachment
import tools.senko.opencord.manager.AttachmentUploader
import tools.senko.opencord.R
import androidx.compose.runtime.mutableStateListOf
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import tools.senko.opencord.manager.PersistentDataManager
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.rest.body.AllowedMentionsBody
import tools.senko.opencord.rest.body.MessageBody
import tools.senko.opencord.rest.body.MessageReferenceBody
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.store.ComposerMode
import tools.senko.opencord.store.ComposerStore
import tools.senko.opencord.store.PermissionStore
import tools.senko.opencord.store.can
import tools.senko.opencord.domain.permissions.DomainPermission
import tools.senko.opencord.ui.viewmodel.base.BasePersistenceViewModel
import tools.senko.opencord.util.collectIn
import tools.senko.opencord.util.throttle

@Stable
class ChatInputViewModel(
    private val api: DiscordApiService,
    private val composer: ComposerStore,
    private val toasts: ToastManager,
    private val uploader: AttachmentUploader,
    private val logger: Logger,
    persistentDataManager: PersistentDataManager,
    private val memberListStore: MemberListStore,
    private val channelStore: ChannelStore,
    private val privateChannelStore: PrivateChannelStore,
    private val emojiStore: EmojiStore,
    private val relationshipStore: RelationshipStore,
    private val gateway: DiscordGateway,
    private val frecency: EmojiFrecency,
    private val permissionStore: PermissionStore,
) : BasePersistenceViewModel(persistentDataManager) {
    /** Attach Files in the open channel: without it the attach button is hidden and pasted images ignored */
    var canAttachFiles by mutableStateOf(true)
        private set

    /** Use External Emojis in the open channel, for the emoji picker */
    var canUseExternalEmoji by mutableStateOf(true)
        private set

    /** Mention @everyone, @here and All Roles: only then are @everyone and @here suggested */
    private var canMentionEveryone = false

    private fun updatePermissions() {
        val channelId = openChannel.value.channelId
        canAttachFiles = permissionStore.can(channelId, DomainPermission.ATTACH_FILES)
        canUseExternalEmoji = permissionStore.can(channelId, DomainPermission.USE_EXTERNAL_EMOJIS)
        canMentionEveryone = openChannel.value.guildId > 0 &&
            permissionStore.can(channelId, DomainPermission.MENTION_EVERYONE)
    }

    /** What can be put in place of the @name, #channel or :emoji: being typed */
    var suggestions by mutableStateOf<List<Suggestion>>(emptyList())
        private set

    private var query: AutocompleteQuery? = null

    /** Suggestions picked for this message, turned into Discord's syntax when it's sent */
    private val picked = mutableMapOf<String, Suggestion>()

    /** Members found by searching the guild (beyond the ones in the member list) */
    private val searchedMembers = mutableMapOf<Long, Suggestion.User>()
    private var searchJob: Job? = null

    /** Where the input's cursor is, from the last edit */
    private var cursor = 0

    /** Set when the text changes from here (a suggestion picked); the input moves its cursor there */
    var cursorRequest by mutableStateOf<Int?>(null)
        private set

    fun consumeCursorRequest() {
        cursorRequest = null
    }

    fun pickSuggestion(suggestion: Suggestion) {
        val current = query ?: return
        val added = Autocomplete.register(picked, suggestion)
        if (suggestion is Suggestion.Emoji) frecency.record(suggestion.emoji)
        val (text, newCursor) = Autocomplete.apply(pendingContent, cursor, current, added)
        pendingContent = text
        cursor = newCursor
        cursorRequest = newCursor
        suggestions = emptyList()
        query = null
    }

    /** The open channel's guild, null in DMs */
    val openGuildId: Long?
        get() = openChannel.value.guildId.takeIf { it > 0 }

    /** Puts an emoji from the picker at the cursor */
    fun insertEmoji(emoji: DomainEmoji) {
        frecency.record(emoji)
        val inserted = when (emoji) {
            is DomainUnicodeEmoji -> emoji.emoji
            is DomainGuildEmoji -> Autocomplete.register(picked, Suggestion.Emoji(emoji)).display + " "
            else -> return
        }
        val (text, newCursor) = Autocomplete.insert(pendingContent, cursor, inserted)
        cursorRequest = newCursor
        setPendingMessage(text, newCursor)
    }

    private fun updateSuggestions(text: String) {
        val newQuery = Autocomplete.queryAt(text.substring(0, cursor.coerceIn(0, text.length)))
        query = newQuery
        if (newQuery == null) {
            suggestions = emptyList()
            return
        }
        val open = openChannel.value
        val guildId = open.guildId.takeIf { it > 0 }
        viewModelScope.launch {
            suggestions = when (newQuery.trigger) {
                '@' -> {
                    val mass = if (canMentionEveryone) Autocomplete.massMentions(newQuery.text) else emptyList()
                    userSuggestions(newQuery.text, guildId, open.channelId).take(MAX_SUGGESTIONS - mass.size) + mass
                }
                '#' -> if (guildId == null) emptyList() else channelSuggestions(newQuery.text, guildId)
                else -> emojiSuggestions(newQuery.text, guildId)
            }.take(MAX_SUGGESTIONS)
        }
        if (newQuery.trigger == '@' && guildId != null && newQuery.text.isNotEmpty()) {
            searchJob?.cancel()
            searchJob = viewModelScope.launch {
                delay(SEARCH_DELAY_MS)
                runCatching { gateway.searchGuildMembers(guildId, newQuery.text) }
            }
        }
    }

    private fun userSuggestions(text: String, guildId: Long?, channelId: Long): List<Suggestion> {
        val candidates = linkedMapOf<Long, Suggestion.User>()
        if (guildId == null) {
            privateChannelStore.getChannel(channelId)?.recipients?.forEach {
                candidates[it.id] = Suggestion.User(it, null)
            }
        } else {
            memberListStore.state.value?.rows?.values?.forEach { row ->
                if (row is MemberListRow.Member) candidates[row.user.id] = Suggestion.User(row.user, row.nick)
            }
            searchedMembers.values.forEach { candidates.putIfAbsent(it.user.id, it) }
        }
        relationshipStore.relationships.value.values
            .filter { it.type == DomainRelationship.Type.Friend && guildId == null }
            .forEach { candidates.putIfAbsent(it.user.id, Suggestion.User(it.user, null)) }
        return Autocomplete.rank(candidates.values.toList(), text) {
            listOfNotNull(it.user.username, it.user.globalName, it.nick)
        }
    }

    private suspend fun channelSuggestions(text: String, guildId: Long): List<Suggestion> {
        val channels = channelStore.fetchChannels(guildId).filter {
            it is DomainTextChannel || it is DomainAnnouncementChannel || it is DomainForumChannel ||
                it is DomainVoiceChannel || (it is DomainThreadChannel && !it.archived)
        }
        return Autocomplete.rank(channels, text) { listOf(it.name) }.map { Suggestion.Channel(it) }
    }

    private fun emojiSuggestions(text: String, guildId: Long?): List<Suggestion> {
        val all = emojiStore.emojis.value
        // The open guild's first, then the rest (others need Nitro, but are still shown)
        val emojis = all[guildId].orEmpty() + all.filterKeys { it != guildId }.values.flatten()
        return Autocomplete.rank(emojis, text) { listOfNotNull(it.name) }.map { Suggestion.Emoji(it) }
    }

    /** Files to send with the next message */
    val attachments = mutableStateListOf<PendingAttachment>()

    /** Whether the message (and its files) is being sent; files show their progress */
    var uploading by mutableStateOf(false)
        private set

    val canSend: Boolean
        get() = sendEnabled && (pendingContent.isNotBlank() || (attachments.isNotEmpty() && mode !is ComposerMode.Edit))

    fun addAttachments(uris: List<Uri>) {
        viewModelScope.launch {
            val room = MAX_ATTACHMENTS - attachments.size
            if (uris.size > room) toasts.showToast(R.string.composer_too_many_files, MAX_ATTACHMENTS)
            for (uri in uris.take(room.coerceAtLeast(0))) {
                uploader.describe(uri)?.let { attachments.add(it) }
            }
        }
    }

    /** Images pasted or sent from the keyboard: kept as copies, then attached */
    fun addReceivedContent(uris: List<Uri>) {
        viewModelScope.launch {
            addAttachments(uris.mapNotNull { uploader.keepCopy(it) })
        }
    }

    fun removeAttachment(attachment: PendingAttachment) {
        if (!uploading) attachments.remove(attachment)
    }

    var sendEnabled by mutableStateOf(true)
        private set
    var pendingContent by mutableStateOf("", neverEqualPolicy())
        private set

    /** Replying to or editing a message, shown above the input */
    var mode by mutableStateOf<ComposerMode>(ComposerMode.Normal)
        private set

    /** The draft from before an edit started, put back when the edit ends */
    private var draftBeforeEdit: String? = null

    /** What was left unsent in other channels, put back when they're opened again */
    private class Draft(
        val text: String,
        val attachments: List<PendingAttachment>,
        val picked: Map<String, Suggestion>,
    )

    private val drafts = mutableMapOf<Long, Draft>()

    /** The channel the text and files in the input belong to */
    private var draftChannelId = openChannel.value.channelId

    /** Keeps what was typed in the channel being left, and brings back the new channel's draft */
    private fun switchDraft(channelId: Long) {
        if (channelId == draftChannelId) return
        // An edit is cancelled by the switch; the draft is what was there before it
        val text = if (mode is ComposerMode.Edit) draftBeforeEdit.orEmpty() else pendingContent
        if (text.isNotEmpty() || attachments.isNotEmpty()) {
            drafts[draftChannelId] = Draft(text, attachments.toList(), picked.toMap())
        } else {
            drafts.remove(draftChannelId)
        }

        draftChannelId = channelId
        val restored = drafts.remove(channelId)
        attachments.clear()
        restored?.attachments?.let(attachments::addAll)
        picked.clear()
        restored?.picked?.let(picked::putAll)
        searchJob?.cancel()
        searchedMembers.clear()
        suggestions = emptyList()
        query = null

        val restoredText = restored?.text.orEmpty()
        cursor = restoredText.length
        // Still editing: the edit ends with the switch and puts this back
        if (mode is ComposerMode.Edit) draftBeforeEdit = restoredText else pendingContent = restoredText
    }

    /** A message that failed to send goes back where it was typed, even if another channel is open now */
    private fun restoreUnsent(channelId: Long, content: String) {
        if (channelId == draftChannelId) {
            if (pendingContent.isEmpty()) pendingContent = content
            return
        }
        val draft = drafts[channelId]
        if (draft == null || draft.text.isEmpty()) {
            drafts[channelId] = Draft(content, draft?.attachments.orEmpty(), draft?.picked.orEmpty())
        }
    }

    /** Sent files leave the input, or the draft they were moved to if the channel was left meanwhile */
    private fun forgetSent(channelId: Long, files: List<PendingAttachment>) {
        if (files.isEmpty()) return
        if (channelId == draftChannelId) {
            attachments.removeAll(files)
            return
        }
        val draft = drafts[channelId] ?: return
        val left = draft.attachments - files.toSet()
        if (draft.text.isEmpty() && left.isEmpty()) {
            drafts.remove(channelId)
        } else {
            drafts[channelId] = Draft(draft.text, left, draft.picked)
        }
    }

    fun setPendingMessage(content: String, cursor: Int = content.length) {
        pendingContent = content
        this.cursor = cursor
        updateSuggestions(content)
        if (mode !is ComposerMode.Edit) startTyping()
    }

    /** The cursor moved without the text changing: the word being completed may be another */
    fun moveCursor(cursor: Int) {
        if (cursor == this.cursor) return
        this.cursor = cursor
        updateSuggestions(pendingContent)
    }

    fun cancelMode() {
        composer.setMode(ComposerMode.Normal)
    }

    fun toggleReplyMention() {
        val reply = mode as? ComposerMode.Reply ?: return
        composer.setMode(reply.copy(mention = !reply.mention))
    }

    fun sendMessage() {
        val content = Autocomplete.expand(pendingContent, picked.values)
        picked.clear()
        suggestions = emptyList()
        val currentMode = mode
        val files = if (currentMode is ComposerMode.Edit) emptyList() else attachments.toList()
        if (content.isBlank() && files.isEmpty()) return

        val channelId = openChannel.value.channelId
        pendingContent = ""
        sendEnabled = false

        viewModelScope.launch {
            try {
                val uploaded = if (files.isNotEmpty()) {
                    uploading = true
                    try {
                        uploader.upload(channelId, files)
                    } catch (e: Exception) {
                        files.forEach { it.progress = 0f }
                        throw UploadFailed(e)
                    }
                } else null

                when (currentMode) {
                    is ComposerMode.Edit -> api.editChannelMessage(
                        channelId = currentMode.message.channelId,
                        messageId = currentMode.message.id,
                        content = content,
                    )
                    is ComposerMode.Reply -> api.postChannelMessage(
                        channelId = channelId,
                        body = MessageBody(
                            content = content,
                            messageReference = MessageReferenceBody(
                                channelId = currentMode.message.channelId.toString(),
                                messageId = currentMode.message.id.toString(),
                                guildId = currentMode.message.guildId?.toString(),
                            ),
                            allowedMentions = AllowedMentionsBody(repliedUser = currentMode.mention),
                            attachments = uploaded,
                        ),
                    )
                    ComposerMode.Normal -> api.postChannelMessage(
                        channelId = channelId,
                        body = MessageBody(content = content, attachments = uploaded),
                    )
                }
                forgetSent(channelId, files)
                if (currentMode !is ComposerMode.Normal) composer.setMode(ComposerMode.Normal)
            } catch (e: Exception) {
                logger.warn("ChatInput", "Failed to send", e)
                // Give the text back so it isn't lost; the files stay picked
                restoreUnsent(channelId, content)
                toasts.showToast(
                    when {
                        e is UploadFailed -> R.string.composer_error_upload
                        currentMode is ComposerMode.Edit -> R.string.composer_error_edit
                        else -> R.string.composer_error_send
                    },
                )
            } finally {
                uploading = false
                sendEnabled = true
            }
        }
    }

    private val startTyping = throttle(9500, viewModelScope) {
        runCatching { api.startTyping(openChannel.value.channelId) }
    }

    init {
        openChannel.collectIn(viewModelScope) {
            switchDraft(it.channelId)
            updatePermissions()
        }
        permissionStore.version.collectIn(viewModelScope) { updatePermissions() }

        gateway.events.filterIsInstance<GuildMemberChunkEvent>().collectIn(viewModelScope) { event ->
            if (event.data.guildId.value != openChannel.value.guildId) return@collectIn
            for (member in event.data.members) {
                val user = member.user?.toDomain() ?: continue
                searchedMembers[user.id] = Suggestion.User(user, member.nick)
            }
            // Show what was found for the word still being typed
            pendingContent.let { if (query?.trigger == '@') updateSuggestions(it) }
        }

        composer.mode.collectIn(viewModelScope) { newMode ->
            val oldMode = mode
            mode = newMode

            when {
                newMode is ComposerMode.Edit -> {
                    if (oldMode !is ComposerMode.Edit) draftBeforeEdit = pendingContent
                    pendingContent = newMode.message.content
                }
                oldMode is ComposerMode.Edit -> {
                    pendingContent = draftBeforeEdit.orEmpty()
                    draftBeforeEdit = null
                }
            }
        }
    }
}

private class UploadFailed(cause: Throwable) : Exception(cause)

private const val MAX_SUGGESTIONS = 8
private const val SEARCH_DELAY_MS = 300L

/** Discord's limit on files per message */
private const val MAX_ATTACHMENTS = 10
