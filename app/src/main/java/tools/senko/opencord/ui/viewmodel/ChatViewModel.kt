package tools.senko.opencord.ui.viewmodel

import tools.senko.opencord.rest.models.message.ApiPollAnswerCount
import tools.senko.opencord.rest.models.message.ApiPollResults
import tools.senko.opencord.domain.permissions.DomainPermission
import tools.senko.opencord.domain.message.DomainMessageUnknown
import tools.senko.opencord.domain.channel.DomainChannel
import tools.senko.opencord.domain.channel.DomainForumChannel
import tools.senko.opencord.domain.channel.DomainThreadChannel
import tools.senko.opencord.util.Timestamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import androidx.compose.runtime.*
import androidx.lifecycle.viewModelScope
import tools.senko.opencord.domain.emoji.DomainEmoji
import tools.senko.opencord.domain.emoji.DomainEmojiIdentifier
import tools.senko.opencord.domain.message.DomainMessage
import tools.senko.opencord.domain.message.DomainMessageRegular
import tools.senko.opencord.manager.PersistentDataManager
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.store.*
import tools.senko.opencord.ui.viewmodel.base.BasePersistenceViewModel
import tools.senko.opencord.util.collectIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterIsInstance
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.gateway.event.MessagePollVoteEvent
import tools.senko.opencord.domain.message.PollVotes
import tools.senko.opencord.domain.message.prerender
import kotlinx.coroutines.withContext
import tools.senko.opencord.R
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.store.ChatNavigator
import tools.senko.opencord.rest.body.CreateThreadBody
import tools.senko.opencord.rest.body.ThreadMessageBody
import kotlinx.coroutines.CancellationException

@Stable
class ChatViewModel(
    private val messageStore: MessageStore,
    private val reactionStore: ReactionStore,
    private val channelStore: ChannelStore,
    private val privateChannelStore: PrivateChannelStore,
    private val composerStore: ComposerStore,
    private val gateway: DiscordGateway,
    private val currentUserStore: CurrentUserStore,
    private val api: DiscordApiService,
    private val persistentDataManager: PersistentDataManager,
    private val unreadStore: UnreadStore,
    private val typingStore: TypingStore,
    private val permissionStore: PermissionStore,
    private val toasts: ToastManager,
    private val navigator: ChatNavigator,
    private val interactions: InteractionStore,
    private val behaviourPrefs: tools.senko.opencord.manager.BehaviourPrefs,
) : BasePersistenceViewModel(persistentDataManager) {
    /** Bot components with an interaction on its way or failed */
    val interactionStates get() = interactions.states

    fun pressButton(message: DomainMessageRegular, button: tools.senko.opencord.domain.message.DomainComponent.Button) =
        interactions.pressButton(message, button)

    fun select(
        message: DomainMessageRegular,
        select: tools.senko.opencord.domain.message.DomainComponent.Select,
        values: List<String>,
    ) = interactions.select(message, select, values)

    /** Hides a bot's answer that only this user could see; Discord doesn't keep those anyway */
    fun dismissEphemeral(messageId: Long) {
        messageStore.dismissEphemeral(messageId)
        val i = getMessageItemIndex(messageId) ?: return
        val topMessage = sortedMessages.getOrNull(i + 1)
        val bottomMessage = sortedMessages.getOrNull(i - 1)
        val canMerge = canMessagesMerge(bottomMessage?.message, topMessage?.message)
        topMessage?.bottomMerged = canMerge
        bottomMessage?.topMerged = canMerge
        sortedMessages.removeAt(i)
        updateDecorations((i - 1).coerceAtLeast(0)..i.coerceAtMost(sortedMessages.lastIndex))
    }

    /** The open channel's guild (-1 for DMs) */
    val guildId: Long
        get() = openChannel.value.guildId

    /** A message to jump to once the channel has loaded (from a mention, a link...) */
    private var pendingJump: Long? = null

    /** False in channels where the user can read but not write */
    var canSendMessages by mutableStateOf(true)
        private set

    private fun updatePermissions() {
        val channel = channel
        canSendMessages = when {
            channel is DomainForumChannel -> false
            channel is DomainThreadChannel ->
                permissionStore.can(channelId, DomainPermission.SEND_MESSAGES_IN_THREADS) &&
                    (!channel.locked || permissionStore.can(channelId, DomainPermission.MANAGE_THREADS))
            else -> permissionStore.can(channelId, DomainPermission.SEND_MESSAGES)
        }
        canPostInForum = channel is DomainForumChannel &&
            permissionStore.can(channelId, DomainPermission.SEND_MESSAGES)
        canCreateThreads = channel != null && channel !is DomainThreadChannel && channel !is DomainForumChannel &&
            !isDirectMessage && permissionStore.can(channelId, DomainPermission.CREATE_PUBLIC_THREADS)
    }

    /** The open guild channel (null for DMs) */
    var channel by mutableStateOf<DomainChannel?>(null)
        private set

    var canCreateThreads by mutableStateOf(false)
        private set

    /** Forums: starting a post takes Send Messages (Discord calls it Create Posts) */
    var canPostInForum by mutableStateOf(false)
        private set

    /** Channels to go back to: opening a thread or forum post from a channel puts it here */
    private val backStack = ArrayDeque<Long>()
    var canGoBack by mutableStateOf(false)
        private set

    /** Opens a thread or forum post, remembering the current channel for [goBack] */
    fun openThread(threadId: Long) {
        if (threadId == channelId) return
        backStack.addLast(channelId)
        canGoBack = true
        setOpenChannel(openChannel.value.guildId, threadId)
        load()
    }

    fun goBack() {
        val previous = backStack.removeLastOrNull() ?: return
        canGoBack = backStack.isNotEmpty()
        setOpenChannel(openChannel.value.guildId, previous)
        load()
    }

    /** Starts a thread on a message and opens it */
    fun createThread(messageId: Long, name: String) {
        val channelId = channelId
        viewModelScope.launch {
            try {
                val thread = api.createThreadFromMessage(channelId, messageId, name)
                channelStore.putThreads(listOf(thread))
                openThread(thread.id.value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                toasts.showToast(R.string.threads_create_error)
            }
        }
    }

    /** Creates a post in the open forum and opens it */
    fun createForumPost(title: String, content: String) {
        val channelId = channelId
        viewModelScope.launch {
            try {
                val thread = api.createThread(
                    channelId,
                    CreateThreadBody(name = title, message = ThreadMessageBody(content)),
                )
                channelStore.putThreads(listOf(thread))
                openThread(thread.id.value)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                toasts.showToast(R.string.forum_post_error)
            }
        }
    }

    /** A channel picked from the drawer starts over */
    fun clearBackStack() {
        backStack.clear()
        canGoBack = false
    }

    sealed interface State {
        object Unselected : State
        object Loading : State
        object Loaded : State
        object Error : State
    }

    @Stable
    class ReactionState(
        val emoji: DomainEmoji,
        val reactionOrder: Long,
        meReacted: Boolean,
        count: Int,
    ) {
        var meReacted by mutableStateOf(meReacted)
        var count by mutableStateOf(count)
    }

    @Stable
    inner class MessageItem(
        message: DomainMessage,
        reactions: List<ReactionState>? = null,
        topMerged: Boolean = false,
    ) {
        var topMerged by mutableStateOf(topMerged)
        var bottomMerged by mutableStateOf(false)
        var message by mutableStateOf(message)
        /** A day separator goes above this message (see [updateDecorations]) */
        var showDaySeparator by mutableStateOf(false)

        /** The "new messages" divider goes above this message */
        var isFirstUnread by mutableStateOf(false)

        var reactions = mutableStateMapOf<DomainEmojiIdentifier, ReactionState>()
            .apply { reactions?.let { putAll(it.map { r -> r.emoji.identifier to r }) } }

        val meMentioned by derivedStateOf {
            when {
                message !is DomainMessageRegular -> false
                message.author.id == currentUserId -> false
                message.mentionEveryone -> true
                message.mentions.any { it.id == currentUserId } -> true
                message.mentionRoles.any { it in myRoleIds } -> true
                else -> false
            }
        }
    }

    var state by mutableStateOf<State>(State.Unselected)
        private set

    var channelName by mutableStateOf("")
        private set

    /** Whether the open channel is a DM or group DM rather than a guild channel */
    var isDirectMessage by mutableStateOf(false)
        private set

    /** The open channel (guild channel or DM) */
    val channelId: Long
        get() = openChannel.value.channelId
    var currentUserId by mutableStateOf<Long?>(null)
        private set

    /** The user's roles in the open guild, for highlighting role mentions */
    private var myRoleIds by mutableStateOf<Set<Long>>(emptySet())

    // Reverse sorted (decreasing) message list
    val sortedMessages = mutableStateListOf<MessageItem>()

    /** Names of the people typing in the open channel */
    var typingUsers by mutableStateOf<List<String>>(emptyList())
        private set

    /** Whether older messages are being fetched (scrolled to the top of what's loaded) */
    var loadingOlder by mutableStateOf(false)
        private set

    /** The very first message of the channel is loaded; nothing older to fetch */
    var reachedStart by mutableStateOf(false)
        private set

    var loadOlderFailed by mutableStateOf(false)
        private set

    /**
     * The last message read when the channel was opened. The "new messages" divider goes
     * above the first message after it; null when there was nothing unread.
     */
    var lastReadAtOpen by mutableStateOf<Long?>(null)
        private set

    /** Builds list items (newest first) with their reactions and merge state */
    /** Adds a message that just arrived at the bottom of the chat */
    private fun addNewest(msg: DomainMessage) {
        if (getMessageItemIndex(msg.id) != null) return
        val topMessage = sortedMessages.getOrNull(0)
        val canMerge = canMessagesMerge(msg, topMessage?.message)

        topMessage?.bottomMerged = canMerge
        sortedMessages.add(0, MessageItem(msg, topMerged = canMerge))
        updateDecorations(0..0)
    }

    private fun buildItems(messagesNewestFirst: List<DomainMessage>): List<MessageItem> {
        val reactionsByMessage = reactionStore.getReactions(messagesNewestFirst.map { it.id })
        val items = messagesNewestFirst.map {
            it.prerender()
            val reactions = reactionsByMessage[it.id].orEmpty().mapIndexed { i, reaction ->
                ReactionState(
                    reactionOrder = i.toLong(),
                    emoji = reaction.emoji,
                    count = reaction.count,
                    meReacted = reaction.meReacted,
                )
            }
            MessageItem(message = it, reactions = reactions)
        }
        for (i in 0 until (items.size - 1)) {
            val canMerge = canMessagesMerge(items[i].message, items[i + 1].message)
            items[i].topMerged = canMerge
            items[i + 1].bottomMerged = canMerge
        }
        return items
    }

    /** Fetches the page of messages before the oldest loaded one */
    fun loadOlder() {
        if (loadingOlder || reachedStart || state != State.Loaded) return
        channelScope.launch { fetchOlderPage() }
    }

    /** @return whether a page was added */
    private suspend fun fetchOlderPage(): Boolean {
        if (loadingOlder || reachedStart) return false
        val oldest = sortedMessages.lastOrNull()?.message ?: return false
        val channelId = channelId

        loadingOlder = true
        loadOlderFailed = false
        try {
            val messages = withContext(Dispatchers.IO) {
                // From Discord, not the cache: cached history can have gaps from
                // sessions that missed messages
                messageStore.fetchMessages(channelId, before = oldest.id, refresh = true)
                    .filter { it.id < oldest.id }
                    .sortedByDescending { it.id }
            }
            val items = withContext(Dispatchers.IO) { buildItems(messages) }

            if (channelId != this.channelId) return false
            items.firstOrNull()?.let { newest ->
                val canMerge = canMessagesMerge(sortedMessages.lastOrNull()?.message, newest.message)
                sortedMessages.lastOrNull()?.topMerged = canMerge
                newest.bottomMerged = canMerge
            }
            val boundary = sortedMessages.size - 1
            sortedMessages.addAll(items)
            reachedStart = messages.size < PAGE_SIZE
            updateDecorations(boundary.coerceAtLeast(0) until sortedMessages.size)
            return items.isNotEmpty()
        } catch (e: CancellationException) {
            // Another channel was opened: not a failure to show
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            loadOlderFailed = true
            return false
        } finally {
            loadingOlder = false
        }
    }

    /** A request for the list to scroll to a message (by list index), set by [jumpToMessage] */
    var scrollRequest by mutableStateOf<Int?>(null)
        private set

    /** The message briefly highlighted after jumping to it */
    var highlightedMessageId by mutableStateOf<Long?>(null)
        private set

    fun consumeScrollRequest() {
        scrollRequest = null
    }

    /**
     * Scrolls to [messageId] and highlights it, loading older pages first when it isn't loaded
     * yet (up to a limit, so a reply to something years old doesn't page through everything).
     */
    fun jumpToMessage(messageId: Long) {
        channelScope.launch {
            var pages = 0
            var index = getMessageIndexLinear(messageId)
            while (index == null && pages < MAX_JUMP_PAGES && !reachedStart) {
                if (!fetchOlderPage()) break
                pages++
                index = getMessageIndexLinear(messageId)
            }
            index ?: return@launch

            scrollRequest = index
            highlightedMessageId = messageId
            delay(HIGHLIGHT_MS)
            if (highlightedMessageId == messageId) highlightedMessageId = null
        }
    }

    private fun getMessageIndexLinear(messageId: Long): Int? =
        getMessageItemIndex(messageId)

    /**
     * Works out the separators above the items at [indices] from their older neighbors.
     * Done here rather than in each list item, so an item doesn't read the whole list
     * (and recompose whenever any message is added).
     */
    private fun updateDecorations(indices: IntRange = sortedMessages.indices) {
        val lastRead = lastReadAtOpen
        for (i in indices) {
            val item = sortedMessages.getOrNull(i) ?: continue
            val message = item.message
            // Messages of unknown types aren't shown, so separators skip over them
            val shown = message !is DomainMessageUnknown
            var older: DomainMessage? = null
            for (j in i + 1 until sortedMessages.size) {
                val candidate = sortedMessages[j].message
                if (candidate !is DomainMessageUnknown) {
                    older = candidate
                    break
                }
            }
            item.showDaySeparator = shown && if (older == null) reachedStart
                else !Timestamp.isSameDay(older.timestamp, message.timestamp)
            item.isFirstUnread = shown && lastRead != null && message.id > lastRead &&
                (older == null || older.id <= lastRead)
        }
    }

    private fun getMessageItemIndex(messageId: Long): Int? {
        return sortedMessages
            .binarySearch { messageId compareTo it.message.id }
            .takeIf { it >= 0 }
    }

    /**
     * What belongs to the open channel: its loading, observers and paging. [load] starts it
     * over. Actions the user took (reactions, votes, new threads) run in [viewModelScope] instead,
     * so a reload doesn't cancel them halfway.
     */
    private var channelScope = newChannelScope()

    private fun newChannelScope() =
        CoroutineScope(viewModelScope.coroutineContext + SupervisorJob(viewModelScope.coroutineContext.job))

    /** The channel [load] last loaded, to tell a reload from opening another channel */
    private var loadedChannelId = 0L

    /** Messages that arrived while the channel was loading, added once the page is in */
    private val arrivedWhileLoading = mutableListOf<DomainMessage>()

    /** Observers that outlive [load] and the channel */
    private val longLivedScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCleared() {
        longLivedScope.cancel()
    }

    /** @param refresh fetch from Discord even when the messages are cached */
    fun load(refresh: Boolean = false) {
        val channelId = openChannel.value.channelId
        if (channelId <= 0L) return

        channelScope.cancel()
        channelScope = newChannelScope()
        arrivedWhileLoading.clear()
        // A reload of the same channel (a new session, Retry) keeps a reply or edit in progress
        if (channelId != loadedChannelId) {
            composerStore.setMode(ComposerMode.Normal)
            loadedChannelId = channelId
        }
        unreadStore.clearManualUnread(channelId)
        tools.senko.opencord.notifications.AppVisibility.viewingChannelId = channelId

        state = State.Loading
        loadingOlder = false
        loadOlderFailed = false
        reachedStart = false
        channelScope.launch(Dispatchers.IO) {
            try {
                val privateChannel = privateChannelStore.getChannel(channelId)
                val guildChannel = if (privateChannel == null) channelStore.fetchChannel(channelId) else null
                val dm = privateChannel
                    ?: if (guildChannel == null) privateChannelStore.fetchChannel(channelId) else null
                val name = dm?.name ?: guildChannel?.name
                    ?: throw Error("Failed to load channel $channelId")

                // A forum shows its posts instead of messages (see ThreadListViewModel)
                if (guildChannel is DomainForumChannel) {
                    withContext(Dispatchers.Main) {
                        channelName = name
                        channel = guildChannel
                        isDirectMessage = false
                        sortedMessages.clear()
                        reachedStart = true
                        updatePermissions()
                        state = State.Loaded
                    }
                    return@launch
                }

                val messages = messageStore.fetchMessages(channelId, refresh = refresh)
                    .sortedByDescending { it.id }

                val messageItems = buildItems(messages)
                val lastRead = unreadStore.getChannel(channelId)?.lastMessageId

                withContext(Dispatchers.Main) {
                    channelName = name
                    channel = guildChannel
                    isDirectMessage = dm != null
                    updatePermissions()
                    reachedStart = messages.size < PAGE_SIZE
                    // Only mark where new messages start when some are from other people
                    lastReadAtOpen = lastRead?.takeIf { read ->
                        messages.any { it.id > read && it.author.id != currentUserId }
                    }

                    sortedMessages.clear()
                    sortedMessages.addAll(messageItems)
                    // What came in during the fetch, unless the page already has it
                    val newestFetched = messageItems.firstOrNull()?.message?.id ?: 0L
                    arrivedWhileLoading
                        .filter { it.id > newestFetched }
                        .sortedBy { it.id }
                        .forEach(::addNewest)
                    arrivedWhileLoading.clear()
                    updateDecorations()

                    state = State.Loaded
                    pendingJump?.let {
                        pendingJump = null
                        jumpToMessage(it)
                    }
                }
            } catch (t: Throwable) {
                t.printStackTrace()

                withContext(Dispatchers.Main) {
                    state = State.Error
                }
            }
        }

        messageStore.observeChannel(channelId).collectIn(channelScope) { event ->
            event.fold(
                onAdd = { msg ->
                    // The list is replaced once the page is in, so hold on to it until then
                    if (state == State.Loading) {
                        arrivedWhileLoading += msg
                    } else {
                        addNewest(msg)
                    }
                },
                onUpdate = { msg ->
                    val i = getMessageItemIndex(msg.id)
                        ?: return@fold
                    val item = sortedMessages[i]
                    val older = sortedMessages.getOrNull(i + 1)
                    val newer = sortedMessages.getOrNull(i - 1)

                    item.message = msg
                    // The message stays where it is: only its own merges are looked at again
                    val mergesUp = canMessagesMerge(msg, older?.message)
                    item.topMerged = mergesUp
                    older?.bottomMerged = mergesUp
                    val mergesDown = canMessagesMerge(newer?.message, msg)
                    item.bottomMerged = mergesDown
                    newer?.topMerged = mergesDown
                },
                onDelete = { data ->
                    val i = getMessageItemIndex(data.messageId.value)
                        ?: return@fold

                    val topMessage = sortedMessages.getOrNull(i + 1)
                    val bottomMessage = sortedMessages.getOrNull(i - 1)
                    val canMerge = canMessagesMerge(bottomMessage?.message, topMessage?.message)

                    topMessage?.bottomMerged = canMerge
                    bottomMessage?.topMerged = canMerge
                    sortedMessages.removeAt(i)
                    updateDecorations((i - 1).coerceAtLeast(0)..i)
                },
            )
        }

        // Renamed, archived or locked while open
        channelStore.observeChannel(channelId).collectIn(channelScope) { event ->
            event.fold(
                onAdd = {},
                onUpdate = { updated ->
                    if (channel != null) {
                        channel = updated
                        channelName = updated.name
                        updatePermissions()
                    }
                },
                onDelete = {},
            )
        }

        typingUsers = emptyList()
        typingStore.observeTyping(channelId).collectIn(channelScope) { typingUsers = it }

        // Also re-checked when roles or overwrites change
        permissionStore.version.collectIn(channelScope) {
            updatePermissions()
            myRoleIds = guildId.takeIf { it > 0 }?.let { permissionStore.myRoles(it) }.orEmpty()
        }

        // Live poll votes; the user's own made here were already applied when voting
        gateway.events.filterIsInstance<MessagePollVoteEvent>().collectIn(channelScope) { event ->
            val data = event.data
            if (data.channelId.value != channelId) return@collectIn
            val item = getMessageItemIndex(data.messageId.value)?.let { sortedMessages.getOrNull(it) } ?: return@collectIn
            val message = item.message as? DomainMessageRegular ?: return@collectIn
            val extras = message.extras ?: return@collectIn
            val poll = extras.poll ?: return@collectIn
            val updated = PollVotes.apply(poll, data.answerId, event.added, mine = data.userId.value == currentUserId)
            if (updated === poll) return@collectIn
            item.message = message.copy(extras = extras.copy(poll = updated))
        }

        reactionStore.observeChannel(channelId).collectIn(channelScope) { event ->
            event.fold(
                onAdd = { /* onAdd doesn't exist */ },
                onUpdate = { data ->
                    val reactions = getMessageItemIndex(data.messageId)
                        ?.let { sortedMessages.getOrNull(it)?.reactions }
                        ?: return@fold

                    reactions.compute(data.emoji.identifier) { _, state ->
                        val newCount = data.countDiff + (state?.count ?: 0)
                        if (newCount <= 0) return@compute null

                        state?.apply {
                            count = newCount
                            data.meReacted?.let { meReacted = it }
                        } ?: ReactionState(
                            reactionOrder = System.currentTimeMillis(),
                            emoji = data.emoji,
                            count = newCount,
                            meReacted = data.meReacted ?: false,
                        )
                    }
                },
                onDelete = { data ->
                    val reactions = getMessageItemIndex(data.messageId)
                        ?.let { sortedMessages.getOrNull(it)?.reactions }
                        ?: return@fold
                    if (data.emoji != null) reactions.remove(data.emoji.identifier) else reactions.clear()
                },
            )
        }
    }

    private var ackJob: Job? = null

    /**
     * Marks the channel read up to its newest message. The chat calls this while the newest
     * message is on screen and the app is in the foreground; it's debounced so scrolling past
     * the bottom or a burst of messages sends one ack. Nothing happens when the user turned
     * automatic marking off (Settings); the channel, server and DM menus still mark read by hand.
     */
    fun markRead() {
        if (!behaviourPrefs.settings.value.autoMarkRead) return
        val newest = sortedMessages.firstOrNull()?.message?.id ?: return
        val channelId = channelId
        if (unreadStore.isManuallyUnread(channelId)) return
        ackJob?.cancel()
        ackJob = viewModelScope.launch {
            delay(ACK_DELAY_MS)
            unreadStore.ack(channelId, newest)
        }
    }

    /** Votes for an answer (or takes the vote back), showing it right away */
    fun votePoll(messageId: Long, answerId: Int) {
        val index = getMessageItemIndex(messageId) ?: return
        val item = sortedMessages.getOrNull(index) ?: return
        val message = item.message as? DomainMessageRegular ?: return
        val extras = message.extras ?: return
        val poll = extras.poll ?: return
        val counts = poll.results?.counts.orEmpty().associateBy { it.id }
        val mine = counts.values.filter { it.meVoted }.map { it.id }.toSet()

        val newVotes = when {
            answerId in mine -> mine - answerId
            poll.allowMultiselect -> mine + answerId
            else -> setOf(answerId)
        }
        val newCounts = poll.answers.map { answer ->
            val old = counts[answer.answerId]
            val had = answer.answerId in mine
            val has = answer.answerId in newVotes
            ApiPollAnswerCount(
                id = answer.answerId,
                count = (old?.count ?: 0) + (if (has && !had) 1 else 0) - (if (had && !has) 1 else 0),
                meVoted = has,
            )
        }
        val results = (poll.results ?: ApiPollResults()).copy(counts = newCounts)
        item.message = message.copy(extras = extras.copy(poll = poll.copy(results = results)))

        val channelId = channelId
        viewModelScope.launch {
            try {
                api.votePoll(channelId, messageId, newVotes.toList())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                item.message = message
                toasts.showToast(R.string.poll_vote_failed)
            }
        }
    }

    fun reactToMessage(messageId: Long, emoji: DomainEmoji) {
        viewModelScope.launch {
            val meReacted = getMessageItemIndex(messageId)
                ?.let { sortedMessages.getOrNull(it)?.reactions?.get(emoji.identifier)?.meReacted }
                ?: false

            try {
                if (meReacted) {
                    api.removeMeReaction(channelId, messageId, emoji)
                } else {
                    api.addMeReaction(channelId, messageId, emoji)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                toasts.showToast(R.string.message_error_react)
            }
        }
    }

    init {
        if (openChannel.value.channelId > 0L) {
            load()
        }

        navigator.pending.collectIn(longLivedScope) { request ->
            if (request == null) return@collectIn
            navigator.consume(request)
            clearBackStack()
            pendingJump = request.messageId
            if (request.channelId == channelId && state == State.Loaded) {
                pendingJump = null
                request.messageId?.let { jumpToMessage(it) }
            } else {
                setOpenChannel(request.guildId, request.channelId)
                load()
            }
        }

        currentUserStore.observeCurrentUser().collectIn(longLivedScope) { user ->
            currentUserId = user.id
        }

        // A new gateway session (not a resume) doesn't replay what was missed while
        // disconnected, so the open channel is fetched again. A chat that failed to load (usually
        // while offline) gets another try too, instead of waiting for Retry
        gateway.events.filterIsInstance<ReadyEvent>().collectIn(longLivedScope) {
            if (state == State.Loaded || state == State.Error) {
                load(refresh = true)
            }
        }
    }

    private companion object {
        const val ACK_DELAY_MS = 750L
        const val PAGE_SIZE = 50
        const val MAX_JUMP_PAGES = 10
        const val HIGHLIGHT_MS = 1600L

        /** Like the official client: same author, within 7 minutes, on the same day */
        const val MERGE_WINDOW_MINUTES = 7
    }

    private fun canMessagesMerge(message: DomainMessage?, prevMessage: DomainMessage?): Boolean {
        return message != null && prevMessage != null
                && message.author.id == prevMessage.author.id
                && prevMessage is DomainMessageRegular
                && message is DomainMessageRegular
                && !message.isReply
                && (message.timestamp - prevMessage.timestamp).inWholeMinutes < MERGE_WINDOW_MINUTES
                && Timestamp.isSameDay(message.timestamp, prevMessage.timestamp)
    }
}
