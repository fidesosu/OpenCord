package tools.senko.opencord.gateway

import com.github.materiiapps.partial.Partial
import tools.senko.opencord.BuildConfig
import tools.senko.opencord.gateway.dto.*
import tools.senko.opencord.gateway.event.Event
import tools.senko.opencord.gateway.event.EventDeserializationStrategy
import tools.senko.opencord.gateway.event.ReadyEvent
import tools.senko.opencord.util.GatewayStats
import tools.senko.opencord.gateway.event.UserSettingsUpdateEvent
import tools.senko.opencord.gateway.io.Capabilities
import tools.senko.opencord.gateway.io.IncomingPayload
import tools.senko.opencord.gateway.io.OpCode
import tools.senko.opencord.gateway.io.OutgoingPayload
import tools.senko.opencord.manager.AccountManager
import tools.senko.opencord.manager.NetworkMonitor
import tools.senko.opencord.provider.PropertyProvider
import tools.senko.opencord.rest.models.ApiSnowflake
import tools.senko.opencord.util.Logger
import io.ktor.client.*
import io.ktor.client.plugins.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.ByteArrayOutputStream
import java.util.zip.Inflater
import java.util.zip.InflaterOutputStream
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import tools.senko.opencord.gateway.io.EventName

interface DiscordGateway : CoroutineScope {
    sealed interface State {
        val active: Boolean
            get() = this is Started || this is Connected

        object Started : State
        object Connected : State
        object Disconnected : State
        object Stopped : State

        /** Discord closed the connection for good (bad token, bad intents...); retrying won't help */
        data class Rejected(val closeCode: Int) : State {
            /** The token was revoked: a new login is the only way back */
            val loggedOut: Boolean
                get() = closeCode == 4004
        }
    }

    val events: SharedFlow<Event>
    val state: SharedFlow<State>

    suspend fun connect()
    suspend fun disconnect()

    suspend fun requestGuildMembers(guildId: Long)

    /** Asks for up to [limit] members whose name starts with [query]; they come as member chunks */
    suspend fun searchGuildMembers(guildId: Long, query: String, limit: Int = 10)

    /** Asks for the member list of [guildId] as seen from [channelId], in [ranges] of list positions */
    suspend fun subscribeToMemberList(guildId: Long, channelId: Long, ranges: List<IntRange>)

    /**
     * Ends what [subscribeToMemberList] asked for in [guildId]: its member list, typing and
     * activities stop coming (messages and the rest of the guild's events don't)
     */
    suspend fun unsubscribeFromGuild(guildId: Long)
    suspend fun updatePresence(presence: UpdatePresence)

    /** Logs an exception thrown by an [onEvent] or [scheduleOnConnection] handler */
    fun reportHandlerError(handler: String, t: Throwable)
}

class DiscordGatewayImpl(
    private val client: HttpClient,
    private val json: Json,
    private val accountManager: AccountManager,
    private val propertyProvider: PropertyProvider,
    private val logger: Logger,
    private val network: NetworkMonitor,
) : DiscordGateway {
    private val job = SupervisorJob()
    override val coroutineContext: CoroutineContext = job + Dispatchers.Default

    private val _events = MutableSharedFlow<Event>()
    override val events = _events.asSharedFlow()

    private val _state = MutableSharedFlow<DiscordGateway.State>(replay = 1)
    override val state = _state.asSharedFlow()

    /** Runs connections one after another until [disconnect] or a fatal close code */
    private var connectionLoop: Job? = null
    private var heartbeatJob: Job? = null
    private var webSocketSession: DefaultClientWebSocketSession? = null
    private var zlibInflater = Inflater()

    // What's needed to resume the session after the connection drops
    private var sessionId: String? = null
    private var resumeGatewayUrl: String? = null
    private var sequenceNumber: Int? = null

    @Volatile
    private var heartbeatAcked = true

    /** Length of the payload being handled, for [GatewayStats] */
    private var lastPayloadLength = 0

    /** Set once a connection reaches READY or RESUMED, so the retry delay starts over */
    @Volatile
    private var reachedReady = false

    init {
        onEvent<ReadyEvent> {
            accountManager.locale = it.data.userSettings.locale
            // A refreshed token (newAuthToken) is taken over by AccountSwitcher, with the saved account
        }

        onEvent<UserSettingsUpdateEvent> {
            val locale = it.data.locale

            if (locale is Partial.Value) {
                accountManager.locale = locale.value
            }
        }
    }

    override fun reportHandlerError(handler: String, t: Throwable) {
        logger.error("Gateway", "Handler for $handler failed", t)
    }

    /** connect() and disconnect() come from different screens and threads; one at a time */
    private val connectionMutex = Mutex()

    override suspend fun connect() = connectionMutex.withLock {
        if (connectionLoop?.isActive == true)
            return@withLock

        connectionLoop = launch { runConnectionLoop() }
    }

    override suspend fun disconnect() = connectionMutex.withLock {
        logger.debug("Gateway", "Disconnecting")
        // The socket isn't tied to the loop's coroutine, so it's closed explicitly (before the
        // loop's cleanup forgets it). Then wait for the loop, so nothing of this connection is
        // emitted after a switch.
        heartbeatJob?.cancel()
        webSocketSession?.let { runCatching { it.close(CloseReason(CloseReason.Codes.NORMAL, "")) } }
        connectionLoop?.cancelAndJoin()
        connectionLoop = null
        webSocketSession = null
        clearSession()
        _state.emit(DiscordGateway.State.Disconnected)
    }

    private suspend fun runConnectionLoop() {
        var failedAttempts = 0

        while (currentCoroutineContext().isActive) {
            if (accountManager.currentAccountToken == null) {
                _state.emit(DiscordGateway.State.Stopped)
                return
            }

            // Offline, every attempt would fail and wake the radio for nothing
            if (!network.available.value) {
                logger.info("Gateway", "Waiting for a network")
                network.available.first { it }
            }

            _state.emit(DiscordGateway.State.Started)
            reachedReady = false
            GatewayStats.connecting()

            val closeCode = try {
                runConnection()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                logger.error("Gateway", "Connection failed", t)
                GatewayStats.failed()
                null
            } finally {
                heartbeatJob?.cancel()
                webSocketSession = null
            }

            _state.emit(DiscordGateway.State.Disconnected)
            logger.info("Gateway", "Connection closed with code $closeCode")
            GatewayStats.closed(closeCode)

            when (closeCode) {
                in FATAL_CLOSE_CODES -> {
                    // Bad token, bad intents and the like: retrying won't help
                    clearSession()
                    _state.emit(DiscordGateway.State.Rejected(checkNotNull(closeCode)))
                    return
                }
                in NEW_SESSION_CLOSE_CODES -> clearSession()
            }

            if (reachedReady) failedAttempts = 0 else failedAttempts++
            // A network coming back (or switching, wifi to mobile) cuts the wait short
            val wasAvailable = network.available.value
            withTimeoutOrNull(retryDelay(failedAttempts)) {
                if (wasAvailable) network.available.first { !it }
                network.available.first { it }
                failedAttempts = 0
            }
        }
    }

    /** Connects and handles the connection until it closes; returns the close code, if any */
    private suspend fun runConnection(): Int? {
        val resumeUrl = resumeGatewayUrl?.takeIf { sessionId != null }
        val url = if (resumeUrl != null) "$resumeUrl/?$GATEWAY_QUERY" else BuildConfig.URL_GATEWAY

        zlibInflater = Inflater()
        heartbeatAcked = true

        val session = client.webSocketSession(url)
        webSocketSession = session

        try {
            for (frame in session.incoming) {
                val payload = decodeFrame(frame) ?: continue
                handlePayload(session, payload)
            }
        } catch (e: ClosedReceiveChannelException) {
            // Closed by the server or by us; the reason says which
        }

        val reason = withTimeoutOrNull(2000L) { session.closeReason.await() }
        return reason?.code?.toInt()
    }

    private fun decodeFrame(frame: Frame): IncomingPayload? {
        val jsonString = when (frame) {
            is Frame.Text -> frame.readText()
            is Frame.Binary -> {
                GatewayStats.received(frame.data.size)
                val inflated = ByteArrayOutputStream()
                InflaterOutputStream(inflated, zlibInflater).use { it.write(frame.data) }
                inflated.toString(Charsets.UTF_8.name())
            }
            else -> return null
        }

        lastPayloadLength = jsonString.length
        // Avoid copying every payload (READY is several MB) into a log string in release builds
        if (BuildConfig.DEBUG) logger.debug("Gateway", "Inbound: $jsonString")
        return try {
            json.decodeFromString<IncomingPayload>(jsonString)
        } catch (e: Exception) {
            logger.error("Gateway", "Failed to decode payload", e)
            null
        }
    }

    private suspend fun handlePayload(
        session: DefaultClientWebSocketSession,
        payload: IncomingPayload,
    ) {
        val (opCode, data, seqNum, eventName) = payload

        if (seqNum != null)
            sequenceNumber = seqNum

        when (opCode) {
            OpCode.Dispatch -> handleDispatch(eventName, data)
            OpCode.Heartbeat -> sendHeartbeat()
            OpCode.Reconnect -> {
                logger.info("Gateway", "Asked to reconnect")
                // Any code other than 1000/1001 keeps the session resumable
                session.close(CloseReason(RECONNECT_CLOSE_CODE, "Reconnect requested"))
            }
            OpCode.Hello -> {
                val interval = json.decodeFromJsonElement<Heartbeat>(data!!).heartbeatInterval
                startHeartbeat(session, interval)

                if (sessionId != null && sequenceNumber != null) {
                    sendResume()
                } else {
                    sendIdentification()
                }
            }
            OpCode.InvalidSession -> {
                val canResume = data?.let { json.decodeFromJsonElement<Boolean>(it) } ?: false
                logger.info("Gateway", "Invalid session, canResume: $canResume")
                GatewayStats.invalidSession()

                // Discord asks for a random wait of 1-5 seconds before trying again
                delay(Random.nextLong(1000L, 5000L))
                if (canResume && sessionId != null && sequenceNumber != null) {
                    sendResume()
                } else {
                    clearSession()
                    sendIdentification()
                }
            }
            OpCode.HeartbeatAck -> heartbeatAcked = true
            else -> {}
        }
    }

    private suspend fun handleDispatch(eventName: EventName?, data: JsonElement?) {
        when (eventName) {
            null, EventName.Unknown -> return
            EventName.Resumed -> {
                logger.info("Gateway", "Session resumed")
                GatewayStats.resumed()
                reachedReady = true
                _state.emit(DiscordGateway.State.Connected)
                return
            }
            else -> {}
        }

        val event = try {
            json.decodeFromJsonElement(EventDeserializationStrategy(eventName), data!!)
        } catch (e: Exception) {
            logger.error("Gateway", "Failed to decode event data for $eventName", e)
            return
        }

        if (event is ReadyEvent) {
            sessionId = event.data.sessionId
            resumeGatewayUrl = event.data.resumeGatewayUrl
            reachedReady = true
            GatewayStats.ready(lastPayloadLength)
            _state.emit(DiscordGateway.State.Connected)
        }

        _events.emit(event)
    }

    private fun startHeartbeat(session: DefaultClientWebSocketSession, interval: Long) {
        heartbeatJob?.cancel()
        heartbeatJob = launch {
            delay((interval * Random.nextDouble()).toLong())
            while (isActive) {
                if (!heartbeatAcked) {
                    // No ack since the last heartbeat: the connection is dead even if the socket isn't
                    logger.info("Gateway", "Heartbeat not acknowledged, reconnecting")
                    GatewayStats.zombie()
                    runCatching { session.close(CloseReason(RECONNECT_CLOSE_CODE, "Zombied connection")) }
                    session.cancel()
                    return@launch
                }

                heartbeatAcked = false
                sendHeartbeat()
                delay(interval)
            }
        }
    }

    private fun clearSession() {
        sessionId = null
        resumeGatewayUrl = null
        sequenceNumber = null
    }

    private suspend fun sendHeartbeat() {
        sendPayload(
            opCode = OpCode.Heartbeat,
            data = sequenceNumber,
        )
    }

    private suspend fun sendIdentification() {
        val token = accountManager.currentAccountToken ?: return
        sendPayload(
            opCode = OpCode.Identify,
            data = Identification(
                token = token,
                capabilities = arrayOf(
                    Capabilities.LAZY_USER_NOTES,
                    Capabilities.NO_AFFINE_USER_IDS,
                    Capabilities.VERSIONED_READ_STATES,
                    Capabilities.VERSIONED_USER_GUILD_SETTINGS,
                    Capabilities.DEDUPLICATE_USER_OBJECTS,
                    Capabilities.MULTIPLE_GUILD_EXPERIMENT_POPULATIONS,
                    Capabilities.AUTH_TOKEN_REFRESH,
                ).fold(0) { a, b -> a or b.value },
                largeThreshold = 100,
                compress = true,
                properties = propertyProvider.xSuperProperties,
                clientState = IdentificationClientState(
                    guildHashes = emptyMap(),
                    highestLastMessageId = "0",
                    readStateVersion = -1,
                    userGuildSettingsVersion = -1,
                ),
            ),
        )
    }

    private suspend fun sendResume() {
        sendPayload(
            opCode = OpCode.Resume,
            data = Resume(
                token = accountManager.currentAccountToken ?: return,
                sessionId = sessionId ?: return,
                sequenceNumber = sequenceNumber ?: return,
            ),
        )
    }

    private suspend inline fun <reified T> sendPayload(opCode: OpCode, data: T?) {
        sendSerializedData(
            OutgoingPayload(
                opCode = opCode,
                data = data,
            ),
        )
    }

    private suspend inline fun <reified T> sendSerializedData(data: T) {
        val json = json.encodeToString(data)
        val session = webSocketSession ?: return
        logger.debug("Gateway", "Outbound: $json")
        session.send(Frame.Text(json))
    }

    override suspend fun requestGuildMembers(guildId: Long) {
        sendPayload(
            opCode = OpCode.RequestGuildMembers,
            data = RequestGuildMembers(
                guildId = ApiSnowflake(guildId),
            ),
        )
    }

    override suspend fun searchGuildMembers(guildId: Long, query: String, limit: Int) {
        sendPayload(
            opCode = OpCode.RequestGuildMembers,
            data = RequestGuildMembers(
                guildId = ApiSnowflake(guildId),
                query = query,
                limit = limit,
            ),
        )
    }

    override suspend fun subscribeToMemberList(guildId: Long, channelId: Long, ranges: List<IntRange>) {
        val subscription = buildJsonObject {
            put("typing", true)
            put("activities", true)
            put("threads", true)
            putJsonObject("channels") {
                putJsonArray(channelId.toString()) {
                    for (range in ranges) {
                        addJsonArray {
                            add(range.first)
                            add(range.last)
                        }
                    }
                }
            }
        }

        sendPayload(
            opCode = OpCode.GuildSubscriptionsBulk,
            data = buildJsonObject {
                putJsonObject("subscriptions") {
                    put(guildId.toString(), subscription)
                }
            },
        )
    }

    override suspend fun unsubscribeFromGuild(guildId: Long) {
        // The same op with everything off and no channels, as the official client sends when
        // a guild is left behind
        sendPayload(
            opCode = OpCode.GuildSubscriptionsBulk,
            data = buildJsonObject {
                putJsonObject("subscriptions") {
                    putJsonObject(guildId.toString()) {
                        put("typing", false)
                        put("activities", false)
                        put("threads", false)
                        putJsonObject("channels") {}
                    }
                }
            },
        )
    }

    override suspend fun updatePresence(presence: UpdatePresence) {
        sendPayload(
            opCode = OpCode.PresenceUpdate,
            data = presence,
        )
    }
}

inline fun <reified E : Event> DiscordGateway.onEvent(
    noinline filterPredicate: suspend (E) -> Boolean = { true },
    crossinline block: suspend (E) -> Unit
) {
    events.buffer(Channel.UNLIMITED)
        .filterIsInstance<E>()
        .filter(filterPredicate)
        // Sequential per subscriber, so an UPDATE is never applied before its CREATE
        .onEach {
            // A handler that throws would otherwise end the subscription and crash the app:
            // the gateway scope has no exception handler. Skip that one event instead.
            try {
                block(it)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                reportHandlerError(E::class.simpleName ?: "event", t)
            }
        }
        .launchIn(this)
}

inline fun DiscordGateway.scheduleOnConnection(
    crossinline block: suspend () -> Unit
) {
    state.buffer(Channel.UNLIMITED)
        .onEach {
            if (it is DiscordGateway.State.Connected) {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    reportHandlerError("connection", t)
                }
            }
        }.launchIn(this)
}

private const val GATEWAY_QUERY = "encoding=json&v=9&compress=zlib-stream"

/** Closing with this keeps the session resumable (1000 and 1001 would end it) */
private const val RECONNECT_CLOSE_CODE: Short = 4000

/** Authentication failed, invalid shard, sharding required, invalid API version, bad intents */
private val FATAL_CLOSE_CODES = setOf(4004, 4010, 4011, 4012, 4013, 4014)

/** Normal close, invalid sequence or session timed out: resuming won't work */
private val NEW_SESSION_CLOSE_CODES = setOf(1000, 1001, 4007, 4009)

/** 1s after a connection that reached READY, otherwise 1s, 2s, 4s ... up to 30s */
private fun retryDelay(failedAttempts: Int): Long =
    if (failedAttempts == 0) 1000L else (1000L shl (failedAttempts - 1).coerceAtMost(5)).coerceAtMost(30_000L)
