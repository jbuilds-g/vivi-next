/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.my.kizzy.gateway

import com.my.kizzy.gateway.entities.Heartbeat
import com.my.kizzy.gateway.entities.Identify.Companion.toIdentifyPayload
import com.my.kizzy.gateway.entities.Payload
import com.my.kizzy.gateway.entities.Ready
import com.my.kizzy.gateway.entities.Resume
import com.my.kizzy.gateway.entities.op.OpCode
import com.my.kizzy.gateway.entities.op.OpCode.DISPATCH
import com.my.kizzy.gateway.entities.op.OpCode.HEARTBEAT
import com.my.kizzy.gateway.entities.op.OpCode.HELLO
import com.my.kizzy.gateway.entities.op.OpCode.IDENTIFY
import com.my.kizzy.gateway.entities.op.OpCode.INVALID_SESSION
import com.my.kizzy.gateway.entities.op.OpCode.PRESENCE_UPDATE
import com.my.kizzy.gateway.entities.op.OpCode.RECONNECT
import com.my.kizzy.gateway.entities.op.OpCode.RESUME
import com.my.kizzy.gateway.entities.presence.Presence
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.header
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import java.util.concurrent.atomic.AtomicLong
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement

/** Modified by Zion Huang */
open class DiscordWebSocket(
    private val token: String,
    private val os: String = "Android",
    private val browser: String = "Discord Android",
    private val device: String = "Generic Android Device",
) : CoroutineScope {
    private val logger = Logger.getLogger(DiscordWebSocket::class.java.name)
    private val gatewayUrl = "wss://gateway.discord.gg/?v=9&encoding=json"
    @Volatile private var websocket: DefaultClientWebSocketSession? = null
    @Volatile private var sequence = 0
    @Volatile private var sessionId: String? = null
    private var heartbeatInterval = 0L
    @Volatile private var resumeGatewayUrl: String? = null
    private var heartbeatJob: Job? = null
    private val connectionLock = Any()
    private val readySocket = MutableStateFlow<DefaultClientWebSocketSession?>(null)
    private val presenceRevision = AtomicLong()
    private val presenceWrites = Mutex()
    private val client: HttpClient = HttpClient {
        install(WebSockets)
    }
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private var connectionJob: Job? = null

    private val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        logger.log(
            Level.WARNING,
            "DiscordWebSocket unhandled error: ${throwable.message}",
            throwable,
        )
    }
    private val scopeJob = SupervisorJob()

    override val coroutineContext: CoroutineContext
        get() = scopeJob + Dispatchers.IO + coroutineExceptionHandler

    fun connect() {
        synchronized(connectionLock) {
            if (!scopeJob.isActive || connectionJob?.isActive == true) return
            val task = launch(start = CoroutineStart.LAZY) { connectionLoop() }
            connectionJob = task
            task.start()
        }
    }

    private suspend fun connectionLoop() {
        val owner = currentCoroutineContext().job
        var backoff = INITIAL_RECONNECT_DELAY
        while (owner.isActive) {
            var session: DefaultClientWebSocketSession? = null
            var reconnectImmediately = false
            try {
                val url = resumeGatewayUrl ?: gatewayUrl
                val opened =
                    client.webSocketSession(url) {
                        header("User-Agent", "Discord-Android/314013;RNA")
                        header("Accept-Language", "en-US")
                        header("Cache-Control", "no-cache")
                        header("Pragma", "no-cache")
                    }
                session = opened
                synchronized(connectionLock) {
                    if (connectionJob !== owner || !owner.isActive) throw CancellationException()
                    websocket = opened
                }
                opened.incoming.receiveAsFlow().collect { frame ->
                    if (frame is Frame.Text) {
                        owner.ensureActive()
                        onMessage(json.decodeFromString(frame.readText()), opened)
                        if (readySocket.value === opened) backoff = INITIAL_RECONNECT_DELAY
                    }
                }
                reconnectImmediately =
                    withTimeoutOrNull(750) { opened.closeReason.await() }?.code?.toInt() == 4000
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.log(Level.WARNING, "Gateway connection error", e)
            } finally {
                synchronized(connectionLock) {
                    if (session != null && websocket === session) {
                        websocket = null
                        readySocket.value = null
                        heartbeatJob?.cancel()
                        heartbeatJob = null
                    }
                }
                session?.let { opened ->
                    withContext(NonCancellable) {
                        try {
                            withTimeoutOrNull(750) { opened.close() }
                        } catch (e: Exception) {
                            logger.log(Level.FINE, "Gateway close interrupted", e)
                        } finally {
                            opened.cancel()
                        }
                    }
                }
            }
            delay(if (reconnectImmediately) 200.milliseconds else backoff)
            if (!reconnectImmediately) backoff = (backoff * 2).coerceAtMost(MAX_RECONNECT_DELAY)
        }
    }

    private suspend fun onMessage(payload: Payload, session: DefaultClientWebSocketSession) {
        logger.info("Gateway received: op=${payload.op}, seq=${payload.s}, event=${payload.t}")
        synchronized(connectionLock) {
            if (websocket !== session) return
            payload.s?.let { sequence = it }
        }
        when (payload.op) {
            DISPATCH ->
                synchronized(connectionLock) {
                    if (websocket === session) {
                        payload.handleDispatch()
                        if (payload.t == "READY" || payload.t == "RESUMED")
                            readySocket.value = session
                    }
                    Unit
                }
            HEARTBEAT -> sendHeartBeat()
            RECONNECT -> reconnectWebSocket()
            INVALID_SESSION -> handleInvalidSession()
            HELLO -> payload.handleHello()
            else -> {}
        }
    }

    open fun Payload.handleDispatch() {
        when (this.t.toString()) {
            "READY" -> {
                val ready = json.decodeFromJsonElement<Ready>(this.d!!)
                sessionId = ready.sessionId
                resumeGatewayUrl = ready.resumeGatewayUrl + "/?v=9&encoding=json"
                logger.info("Gateway: Session ready")
                return
            }

            "RESUMED" -> {
                logger.info("Gateway: Session Resumed")
            }

            else -> {}
        }
    }

    private suspend inline fun handleInvalidSession() {
        readySocket.value = null
        logger.warning("Gateway: Handling Invalid Session. Sending Identify after 150ms")
        delay(150)
        sendIdentify()
    }

    private suspend inline fun Payload.handleHello() {
        if (sequence > 0 && !sessionId.isNullOrBlank()) {
            sendResume()
        } else {
            sendIdentify()
        }
        heartbeatInterval = json.decodeFromJsonElement<Heartbeat>(this.d!!).heartbeatInterval
        logger.info("Gateway: Setting heartbeatInterval=$heartbeatInterval")
        startHeartbeatJob(heartbeatInterval)
    }

    private suspend fun sendHeartBeat() {
        logger.info("Gateway: Sending $HEARTBEAT with seq: $sequence")
        send(
            op = HEARTBEAT,
            d = if (sequence == 0) "null" else sequence.toString(),
        )
    }

    private suspend inline fun reconnectWebSocket() {
        try {
            websocket?.close(
                CloseReason(
                    code = 4000,
                    message = "Attempting to reconnect",
                ),
            )
        } catch (e: Exception) {
            logger.log(Level.WARNING, "Error during websocket reconnect", e)
        }
    }

    private suspend fun sendIdentify() {
        logger.info("Gateway: Sending $IDENTIFY")
        send(
            op = IDENTIFY,
            d =
                token.toIdentifyPayload(
                    os = os,
                    browser = browser,
                    device = device,
                ),
        )
    }

    private suspend fun sendResume() {
        logger.info("Gateway: Sending $RESUME")
        send(
            op = RESUME,
            d =
                Resume(
                    seq = sequence,
                    sessionId = sessionId,
                    token = token,
                ),
        )
    }

    private suspend fun startHeartbeatJob(interval: Long) {
        heartbeatJob?.cancel()
        heartbeatJob =
            CoroutineScope(currentCoroutineContext()).launch {
                try {
                    while (isActive) {
                        sendHeartBeat()
                        delay(interval)
                    }
                } catch (e: CancellationException) {
                    // Heartbeat cancelled normally
                } catch (e: Exception) {
                    logger.log(Level.WARNING, "Heartbeat error: ${e.message}")
                }
            }
    }

    @OptIn(DelicateCoroutinesApi::class)
    fun isWebSocketConnected(): Boolean {
        return websocket?.incoming != null && websocket?.outgoing?.isClosedForSend == false
    }

    private suspend inline fun <reified T> send(
        op: OpCode,
        d: T?,
        session: DefaultClientWebSocketSession? = websocket,
    ) {
        try {
            if (session?.isActive == true) {
                val payload =
                    json.encodeToString(
                        Payload(
                            op = op,
                            d = json.encodeToJsonElement(d),
                        ),
                    )
                logger.fine("Gateway sending opcode $op")
                session.send(Frame.Text(payload))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.log(Level.WARNING, "Gateway error sending payload $op: ${e.message}")
        }
    }

    fun close() {
        synchronized(connectionLock) {
            presenceRevision.incrementAndGet()
            readySocket.value = null
            websocket = null
            heartbeatJob?.cancel()
            heartbeatJob = null
            resumeGatewayUrl = null
            sessionId = null
            sequence = 0
            connectionJob?.cancel()
            connectionJob = null
        }
    }

    fun dispose() {
        close()
        scopeJob.cancel()
        client.close()
    }

    suspend fun sendActivity(presence: Presence) {
        currentCoroutineContext().ensureActive()
        val revision = presenceRevision.incrementAndGet()
        val sent =
            withTimeoutOrNull(5000) {
                val session = readySocket.filterNotNull().first()
                presenceWrites.withLock {
                    if (presenceRevision.get() == revision && readySocket.value === session) {
                        send(PRESENCE_UPDATE, presence, session)
                    }
                    Unit
                }
            }
        if (sent == null && presenceRevision.get() == revision) {
            logger.warning("Gateway: Timeout waiting to send presence")
        }
    }

    companion object {
        private val INITIAL_RECONNECT_DELAY = 1.seconds
        private val MAX_RECONNECT_DELAY = 60.seconds
    }
}
