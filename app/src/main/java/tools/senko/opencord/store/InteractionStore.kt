package tools.senko.opencord.store

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import tools.senko.opencord.R
import tools.senko.opencord.domain.message.DomainComponent
import tools.senko.opencord.domain.message.DomainMessageRegular
import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.dto.AutocompleteChoice
import tools.senko.opencord.gateway.event.AutocompleteResponseEvent
import tools.senko.opencord.gateway.event.InteractionModalCreateEvent
import tools.senko.opencord.gateway.event.InteractionStateEvent
import tools.senko.opencord.gateway.onEvent
import tools.senko.opencord.manager.ToastManager
import tools.senko.opencord.rest.body.InteractionPayload
import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.util.Logger
import tools.senko.opencord.util.NonceGenerator

/**
 * Sends interactions (button presses, select choices, commands, forms) and follows them
 * through the gateway: pending until the bot answers, failed when it doesn't, and forms the
 * bot opens in reply.
 */
interface InteractionStore {
    /** Components with an interaction on its way or failed, by [componentKey] */
    val states: StateFlow<Map<String, InteractionState>>

    /** A form a bot opened in reply to this session's interaction, until it's sent or dismissed */
    val modal: StateFlow<DomainModal?>

    fun pressButton(message: DomainMessageRegular, button: DomainComponent.Button)
    fun select(message: DomainMessageRegular, select: DomainComponent.Select, values: List<String>)

    /** Runs a slash command; false when it couldn't be sent */
    suspend fun runCommand(
        applicationId: Long,
        guildId: Long?,
        channelId: Long,
        command: JsonObject,
        options: JsonArray,
        attachments: JsonArray = JsonArray(emptyList()),
    ): Boolean

    /** The bot's suggestions for the option marked focused in [options], or empty after a while */
    suspend fun autocomplete(
        applicationId: Long,
        guildId: Long?,
        channelId: Long,
        command: JsonObject,
        options: JsonArray,
    ): List<AutocompleteChoice>

    /** Sends the open form with its [values] (by input custom id); false when it couldn't be sent */
    suspend fun submitModal(values: List<Pair<String, String>>): Boolean
    fun dismissModal()

    /** Forgets the current account's interactions, for switching accounts */
    fun clear()

    companion object {
        fun componentKey(messageId: Long, customId: String) = "$messageId:$customId"
    }
}

enum class InteractionState { Sending, Failed }

/** A bot's form: text inputs, filled in and sent back */
@Immutable
data class DomainModal(
    val id: Long,
    val customId: String,
    val title: String,
    val applicationName: String,
    val inputs: List<Input>,
    internal val context: InteractionPayload.Context,
) {
    @Immutable
    data class Input(
        val customId: String,
        val label: String,
        val paragraph: Boolean,
        val required: Boolean,
        val minLength: Int?,
        val maxLength: Int?,
        val placeholder: String?,
        val value: String,
    )
}

class InteractionStoreImpl(
    private val api: DiscordApiService,
    private val gateway: DiscordGateway,
    private val sessions: SessionStore,
    private val toasts: ToastManager,
    private val logger: Logger,
) : InteractionStore {
    private val _states = MutableStateFlow<Map<String, InteractionState>>(emptyMap())
    override val states = _states.asStateFlow()

    private val _modal = MutableStateFlow<DomainModal?>(null)
    override val modal = _modal.asStateFlow()

    /** What each nonce sent this session was for */
    private class Sent(val context: InteractionPayload.Context, val componentKey: String?, val isCommand: Boolean)

    // Only recent nonces get answers; older ones are dropped instead of kept for the whole session
    private val sent = object : LinkedHashMap<String, Sent>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Sent>?) = size > MAX_SENT
    }
    private val autocompletes = mutableMapOf<String, CompletableDeferred<List<AutocompleteChoice>>>()
    private var lastNonce = 0UL

    init {
        gateway.onEvent<InteractionStateEvent> { event ->
            val nonce = event.data.nonce ?: return@onEvent
            val entry = synchronized(sent) { sent[nonce] } ?: return@onEvent
            when (event.kind) {
                InteractionStateEvent.Kind.Created -> {}
                InteractionStateEvent.Kind.Succeeded -> entry.componentKey?.let { setState(it, null) }
                InteractionStateEvent.Kind.Failed -> {
                    entry.componentKey?.let { setState(it, InteractionState.Failed) }
                    if (entry.isCommand) toasts.showToast(R.string.interaction_failed_command)
                }
            }
        }

        gateway.onEvent<InteractionModalCreateEvent> { event ->
            val data = event.data
            val entry = data.nonce?.let { synchronized(sent) { sent[it] } } ?: return@onEvent
            entry.componentKey?.let { setState(it, null) }
            _modal.value = DomainModal(
                id = data.id.value,
                customId = data.customId,
                title = data.title,
                applicationName = data.application.name,
                inputs = data.components
                    .flatMap { row ->
                        when (row.type) {
                            ACTION_ROW -> row.components
                            // Newer forms wrap each input in a label
                            LABEL -> listOfNotNull(row.component?.copy(label = row.label))
                            else -> listOf(row)
                        }
                    }
                    .filter { it.type == TEXT_INPUT && it.customId != null }
                    .map {
                        DomainModal.Input(
                            customId = it.customId!!,
                            label = it.label.orEmpty(),
                            paragraph = it.style == 2,
                            required = it.required ?: true,
                            minLength = it.minLength,
                            maxLength = it.maxLength,
                            placeholder = it.placeholder,
                            value = it.value.orEmpty(),
                        )
                    },
                context = entry.context.copy(applicationId = data.application.id.value),
            )
        }

        gateway.onEvent<AutocompleteResponseEvent> { event ->
            val nonce = event.data.nonce ?: return@onEvent
            synchronized(autocompletes) { autocompletes.remove(nonce) }?.complete(event.data.choices)
        }
    }

    override fun pressButton(message: DomainMessageRegular, button: DomainComponent.Button) {
        val customId = button.customId ?: return
        sendComponent(message, customId, BUTTON, values = null)
    }

    override fun select(message: DomainMessageRegular, select: DomainComponent.Select, values: List<String>) {
        sendComponent(message, select.customId, select.kind.type, values)
    }

    private fun sendComponent(message: DomainMessageRegular, customId: String, componentType: Int, values: List<String>?) {
        val applicationId = message.applicationId ?: return
        val key = InteractionStore.componentKey(message.id, customId)
        if (states.value[key] == InteractionState.Sending) return
        val context = context(applicationId, message.guildId, message.channelId) ?: return
        val payload = InteractionPayload.component(
            context = context,
            messageId = message.id,
            messageFlags = message.extras?.flags ?: 0,
            componentType = componentType,
            customId = customId,
            values = values,
        )
        synchronized(sent) { sent[context.nonce] = Sent(context, key, isCommand = false) }
        setState(key, InteractionState.Sending)

        gateway.launch {
            if (!post(payload)) {
                setState(key, InteractionState.Failed)
                return@launch
            }
            // Discord says when the bot fails to answer; this only covers a lost event
            delay(GIVE_UP_MS)
            if (states.value[key] == InteractionState.Sending) setState(key, InteractionState.Failed)
        }
    }

    override suspend fun runCommand(
        applicationId: Long,
        guildId: Long?,
        channelId: Long,
        command: JsonObject,
        options: JsonArray,
        attachments: JsonArray,
    ): Boolean {
        val context = context(applicationId, guildId, channelId) ?: return false
        synchronized(sent) { sent[context.nonce] = Sent(context, componentKey = null, isCommand = true) }
        return post(InteractionPayload.command(context, command, options, attachments))
    }

    override suspend fun autocomplete(
        applicationId: Long,
        guildId: Long?,
        channelId: Long,
        command: JsonObject,
        options: JsonArray,
    ): List<AutocompleteChoice> {
        val context = context(applicationId, guildId, channelId, quiet = true) ?: return emptyList()
        val answer = CompletableDeferred<List<AutocompleteChoice>>()
        synchronized(autocompletes) { autocompletes[context.nonce] = answer }
        return try {
            if (!post(InteractionPayload.command(context, command, options, autocomplete = true), quiet = true)) {
                return emptyList()
            }
            withTimeoutOrNull(AUTOCOMPLETE_TIMEOUT_MS) { answer.await() }.orEmpty()
        } finally {
            synchronized(autocompletes) { autocompletes.remove(context.nonce) }
        }
    }

    override suspend fun submitModal(values: List<Pair<String, String>>): Boolean {
        val modal = _modal.value ?: return false
        val context = context(modal.context.applicationId, modal.context.guildId, modal.context.channelId) ?: return false
        synchronized(sent) { sent[context.nonce] = Sent(context, componentKey = null, isCommand = true) }
        val ok = post(InteractionPayload.modalSubmit(context, modal.id, modal.customId, values))
        if (ok) _modal.value = null
        return ok
    }

    override fun clear() {
        synchronized(sent) { sent.clear() }
        synchronized(autocompletes) {
            autocompletes.values.forEach { it.cancel() }
            autocompletes.clear()
        }
        _states.value = emptyMap()
        _modal.value = null
    }

    override fun dismissModal() {
        _modal.value = null
    }

    private fun context(applicationId: Long, guildId: Long?, channelId: Long, quiet: Boolean = false): InteractionPayload.Context? {
        val sessionId = sessions.sessionId
        if (sessionId == null) {
            // Not connected yet: Discord needs the session to send the answer to
            if (!quiet) toasts.showToast(R.string.interaction_not_connected)
            return null
        }
        return InteractionPayload.Context(applicationId, guildId, channelId, sessionId, nextNonce())
    }

    private suspend fun post(payload: JsonObject, quiet: Boolean = false): Boolean = try {
        api.createInteraction(payload)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logger.warn("Interactions", "Failed to send interaction", e)
        if (!quiet) toasts.showToast(R.string.interaction_failed_send)
        false
    }

    /** Snowflake nonces like the official clients', unique even within the same millisecond */
    private fun nextNonce(): String = synchronized(this) {
        val now = NonceGenerator.nowSnowflake().toULong()
        lastNonce = if (now > lastNonce) now else lastNonce + 1UL
        lastNonce.toString()
    }

    private fun setState(key: String, state: InteractionState?) {
        _states.update { if (state == null) it - key else it + (key to state) }
    }

    private companion object {
        const val ACTION_ROW = 1
        const val BUTTON = 2
        const val TEXT_INPUT = 4
        const val LABEL = 18
        const val GIVE_UP_MS = 15_000L
        const val AUTOCOMPLETE_TIMEOUT_MS = 5_000L
    }
}

/** How many sent interactions are remembered for their answers */
private const val MAX_SENT = 64
