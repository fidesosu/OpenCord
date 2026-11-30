package tools.senko.opencord.ui.viewmodel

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
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterIsInstance
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.event.ReadyEvent
import kotlinx.coroutines.withContext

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
) : BasePersistenceViewModel(persistentDataManager) {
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
        var reactions = mutableStateMapOf<DomainEmojiIdentifier, ReactionState>()
            .apply { reactions?.let { putAll(it.map { r -> r.emoji.identifier to r }) } }

        val meMentioned by derivedStateOf {
            when {
                message !is DomainMessageRegular -> false
                message.mentionEveryone -> true
                message.mentions.any { it.id == currentUserId } -> true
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

    // Reverse sorted (decreasing) message list
    val sortedMessages = mutableStateListOf<MessageItem>()

    private fun getMessageItemIndex(messageId: Long): Int? {
        return sortedMessages
            .binarySearch { messageId compareTo it.message.id }
            .takeIf { it >= 0 }
    }

    /** Observers that outlive [load], which cancels everything in [viewModelScope] */
    private val longLivedScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCleared() {
        longLivedScope.cancel()
    }

    /** @param refresh fetch from Discord even when the messages are cached */
    fun load(refresh: Boolean = false) {
        val channelId = openChannel.value.channelId
        if (channelId <= 0L) return

        viewModelScope.coroutineContext.cancelChildren()
        composerStore.setMode(ComposerMode.Normal)

        state = State.Loading
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val privateChannel = privateChannelStore.getChannel(channelId)
                val guildChannel = if (privateChannel == null) channelStore.fetchChannel(channelId) else null
                val dm = privateChannel
                    ?: if (guildChannel == null) privateChannelStore.fetchChannel(channelId) else null
                val name = dm?.name ?: guildChannel?.name
                    ?: throw Error("Failed to load channel $channelId")
                val messages = messageStore.fetchMessages(channelId, refresh = refresh)
                    .sortedByDescending { it.id }

                val messageItems = messages.map {
                    val reactions = reactionStore.getReactions(it.id).mapIndexed { i, reaction ->
                        ReactionState(
                            reactionOrder = i.toLong(),
                            emoji = reaction.emoji,
                            count = reaction.count,
                            meReacted = reaction.meReacted,
                        )
                    }

                    MessageItem(
                        message = it,
                        reactions = reactions,
                    )
                }

                for (i in 0 until (messageItems.size - 1)) {
                    val curMessage = messageItems[i]
                    val prevMessage = messageItems[i + 1]

                    val canMerge = canMessagesMerge(curMessage.message, prevMessage.message)
                    curMessage.topMerged = canMerge
                    prevMessage.bottomMerged = canMerge
                }

                withContext(Dispatchers.Main) {
                    channelName = name
                    isDirectMessage = dm != null

                    sortedMessages.clear()
                    sortedMessages.addAll(messageItems)

                    state = State.Loaded
                }
            } catch (t: Throwable) {
                t.printStackTrace()

                withContext(Dispatchers.Main) {
                    state = State.Error
                }
            }
        }

        messageStore.observeChannel(channelId).collectIn(viewModelScope) { event ->
            event.fold(
                onAdd = { msg ->
                    val topMessage = sortedMessages.getOrNull(0)
                    val canMerge = canMessagesMerge(msg, topMessage?.message)

                    sortedMessages.getOrNull(0)?.bottomMerged = canMerge
                    sortedMessages.add(0, MessageItem(msg, topMerged = canMerge))
                },
                onUpdate = { msg ->
                    val i = getMessageItemIndex(msg.id)
                        ?: return@fold

                    val topMessage = sortedMessages.getOrNull(i + 1)
                    val bottomMessage = sortedMessages.getOrNull(i - 1)
                    val canMerge = canMessagesMerge(bottomMessage?.message, topMessage?.message)

                    topMessage?.bottomMerged = canMerge
                    bottomMessage?.topMerged = canMerge
                    sortedMessages.getOrNull(i)?.message = msg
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
                },
            )
        }

        reactionStore.observeChannel(channelId).collectIn(viewModelScope) { event ->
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
                    getMessageItemIndex(data.messageId)
                        ?.let { sortedMessages.getOrNull(it)?.reactions?.clear() }
                },
            )
        }
    }

    private var ackJob: Job? = null

    /**
     * Marks the channel read up to its newest message. The chat calls this while the newest
     * message is on screen and the app is in the foreground; it's debounced so scrolling past
     * the bottom or a burst of messages sends one ack.
     */
    fun markRead() {
        val newest = sortedMessages.firstOrNull()?.message?.id ?: return
        val channelId = channelId
        ackJob?.cancel()
        ackJob = viewModelScope.launch {
            delay(ACK_DELAY_MS)
            unreadStore.ack(channelId, newest)
        }
    }

    fun reactToMessage(messageId: Long, emoji: DomainEmoji) {
        viewModelScope.launch {
            val meReacted = getMessageItemIndex(messageId)
                ?.let { sortedMessages.getOrNull(it)?.reactions?.get(emoji.identifier)?.meReacted }
                ?: false

            if (meReacted) {
                api.removeMeReaction(channelId, messageId, emoji)
            } else {
                api.addMeReaction(channelId, messageId, emoji)
            }
        }
    }

    init {
        if (openChannel.value.channelId > 0L) {
            load()
        }

        currentUserStore.observeCurrentUser().collectIn(longLivedScope) { user ->
            currentUserId = user.id
        }

        // A new gateway session (not a resume) doesn't replay what was missed while
        // disconnected, so the open channel is fetched again
        gateway.events.filterIsInstance<ReadyEvent>().collectIn(longLivedScope) {
            if (state == State.Loaded) {
                load(refresh = true)
            }
        }
    }

    private companion object {
        const val ACK_DELAY_MS = 750L
    }

    private fun canMessagesMerge(message: DomainMessage?, prevMessage: DomainMessage?): Boolean {
        return message != null && prevMessage != null
                && message.author.id == prevMessage.author.id
                && prevMessage is DomainMessageRegular
                && message is DomainMessageRegular
                && !message.isReply
                && (message.timestamp - prevMessage.timestamp).inWholeMinutes < 1
                && message.attachments.isEmpty()
                && prevMessage.attachments.isEmpty()
                && message.embeds.isEmpty()
                && prevMessage.embeds.isEmpty()
    }
}
