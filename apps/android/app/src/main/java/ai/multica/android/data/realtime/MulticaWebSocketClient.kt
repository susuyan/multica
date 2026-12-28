package ai.multica.android.data.realtime

import ai.multica.android.data.model.MulticaJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min
import kotlin.random.Random

data class WsIncomingEvent(
    val type: String,
    val payload: JsonElement?,
    val actorId: String?,
)

class MulticaWebSocketClient(
    private val apiUrl: String,
    private val workspaceSlug: String,
    private val getToken: () -> String?,
    private val clientVersion: String = "0.1.0",
    private val http: OkHttpClient = defaultClient(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val _events = MutableSharedFlow<WsIncomingEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<WsIncomingEvent> = _events.asSharedFlow()

    private val _reconnected = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val reconnected: SharedFlow<Unit> = _reconnected.asSharedFlow()

    private val lock = Any()
    private var state: State = State.IDLE
    private var socket: WebSocket? = null
    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null
    private var heartbeatJob: Job? = null
    private var pongJob: Job? = null
    private val awaitingPong = AtomicBoolean(false)
    private var hasConnectedBefore = false
    private var authenticatedSocket: WebSocket? = null

    private val taskSubscriptions = ConcurrentHashMap<String, CopyOnWriteArraySet<(()-> Unit)?>>()
    private val taskRetryJobs = ConcurrentHashMap<String, Job>()

    fun connect() {
        synchronized(lock) {
            if (state == State.ACTIVE) return
            state = State.ACTIVE
        }
        openSocket()
    }

    fun disconnect() {
        synchronized(lock) {
            state = State.IDLE
            reconnectAttempt = 0
            hasConnectedBefore = false
        }
        clearReconnect()
        teardownSocket()
        taskSubscriptions.clear()
        cancelTaskRetry()
    }

    fun pause() {
        synchronized(lock) {
            if (state != State.ACTIVE) return
            state = State.PAUSED
        }
        clearReconnect()
        teardownSocket()
    }

    fun resume() {
        synchronized(lock) {
            if (state == State.IDLE) return
            state = State.ACTIVE
        }
        forceReconnect()
    }

    fun forceReconnect() {
        synchronized(lock) {
            if (state != State.ACTIVE) return
            reconnectAttempt = 0
        }
        clearReconnect()
        teardownSocket()
        openSocket()
    }

    fun subscribeTask(taskId: String, onSubscribed: (() -> Unit)? = null): () -> Unit {
        val callbacks = taskSubscriptions.getOrPut(taskId) { CopyOnWriteArraySet() }
        val first = callbacks.isEmpty()
        callbacks.add(onSubscribed)
        if (first) sendTaskScopeFrame("subscribe", taskId)
        return {
            val current = taskSubscriptions[taskId]
            if (current != null && current.remove(onSubscribed) && current.isEmpty()) {
                taskSubscriptions.remove(taskId)
                sendTaskScopeFrame("unsubscribe", taskId)
            }
        }
    }

    private fun openSocket() {
        val url = buildUrl()
        val request = Request.Builder().url(url).build()
        val listener = SocketListener()
        val ws = http.newWebSocket(request, listener)
        synchronized(lock) {
            socket = ws
        }
    }

    private fun buildUrl(): String {
        val wsBase = apiUrl.trimEnd('/')
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://")
        val httpUrl = "$wsBase/ws".replaceFirst("wss://", "https://").replaceFirst("ws://", "http://")
        val built = httpUrl.toHttpUrl().newBuilder()
            .addQueryParameter("workspace_slug", workspaceSlug)
            .addQueryParameter("client_platform", "mobile")
            .addQueryParameter("client_os", "android")
            .addQueryParameter("client_version", clientVersion)
            .addQueryParameter("task_messages", "subscribed")
            .build()
            .toString()
        return built.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")
    }

    private inner class SocketListener : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            val token = getToken().orEmpty()
            val auth = buildJsonObject {
                put("type", "auth")
                put(
                    "payload",
                    buildJsonObject { put("token", token) },
                )
            }
            webSocket.send(MulticaJson.encodeToString(JsonObject.serializer(), auth))
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val obj = try {
                MulticaJson.parseToJsonElement(text).jsonObject
            } catch (_: Exception) {
                return
            }
            val type = obj["type"]?.jsonPrimitive?.contentOrNull
            if (type.isNullOrBlank()) return
            when (type) {
                "auth_ack" -> onAuthenticated(webSocket)
                "pong" -> onPong()
                "subscribe_ack", "subscribe_error", "unsubscribe_ack" -> onScopeFrame(type, obj["payload"])
                else -> {
                    val actorId = obj["actor_id"]?.jsonPrimitive?.contentOrNull
                    _events.tryEmit(WsIncomingEvent(type, obj["payload"], actorId))
                }
            }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            handleClose(webSocket)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            handleClose(webSocket)
        }
    }

    private fun handleClose(webSocket: WebSocket) {
        val shouldReconnect: Boolean
        synchronized(lock) {
            if (socket !== webSocket) return
            socket = null
            authenticatedSocket = null
            shouldReconnect = state == State.ACTIVE
        }
        clearHeartbeat()
        if (shouldReconnect) scheduleReconnect()
    }

    private fun onAuthenticated(webSocket: WebSocket) {
        val fireReconnect: Boolean
        synchronized(lock) {
            reconnectAttempt = 0
            authenticatedSocket = webSocket
            fireReconnect = hasConnectedBefore
            hasConnectedBefore = true
        }
        startHeartbeat()
        for (taskId in taskSubscriptions.keys) {
            sendTaskScopeFrame("subscribe", taskId)
        }
        if (fireReconnect) {
            _reconnected.tryEmit(Unit)
        }
    }

    private fun sendTaskScopeFrame(type: String, taskId: String) {
        cancelTaskRetry(taskId)
        val ws: WebSocket?
        synchronized(lock) {
            ws = socket
            if (ws == null || ws !== authenticatedSocket) return
        }
        val frame = buildJsonObject {
            put("type", type)
            put(
                "payload",
                buildJsonObject {
                    put("scope", "task")
                    put("id", taskId)
                },
            )
        }
        ws?.send(MulticaJson.encodeToString(JsonObject.serializer(), frame))
    }

    private fun onScopeFrame(type: String, payload: JsonElement?) {
        val obj = payload as? JsonObject ?: return
        val scopeName = obj["scope"]?.jsonPrimitive?.contentOrNull
        val id = obj["id"]?.jsonPrimitive?.contentOrNull
        if (scopeName != "task" || id.isNullOrBlank()) return
        if (type == "subscribe_ack") {
            cancelTaskRetry(id)
            taskSubscriptions[id]?.forEach { cb ->
                try {
                    cb?.invoke()
                } catch (_: Exception) {
                }
            }
            return
        }
        if (type == "subscribe_error") {
            val error = obj["error"]?.jsonPrimitive?.contentOrNull
            if (error != "lookup_failed") return
            cancelTaskRetry(id)
            taskRetryJobs[id] = scope.launch {
                delay(TASK_SUBSCRIBE_RETRY_MS)
                taskRetryJobs.remove(id)
                if (taskSubscriptions.containsKey(id)) sendTaskScopeFrame("subscribe", id)
            }
        }
    }

    private fun scheduleReconnect() {
        synchronized(lock) {
            if (state != State.ACTIVE) return
            reconnectAttempt += 1
            val exp = min(reconnectAttempt, RECONNECT_MAX_EXPONENT)
            val ceiling = min(RECONNECT_BASE_MS * (1L shl exp), RECONNECT_CAP_MS)
            val delayMs = if (ceiling <= 0L) 0L else Random.nextLong(ceiling)
            reconnectJob?.cancel()
            reconnectJob = scope.launch {
                delay(delayMs)
                val active = synchronized(lock) { state == State.ACTIVE }
                if (active) openSocket()
            }
        }
    }

    private fun clearReconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
    }

    private fun startHeartbeat() {
        clearHeartbeat()
        heartbeatJob = scope.launch {
            while (isActive) {
                sendHeartbeat()
                delay(HEARTBEAT_INTERVAL_MS)
            }
        }
    }

    private fun sendHeartbeat() {
        val ws: WebSocket?
        val active: Boolean
        synchronized(lock) {
            ws = socket
            active = state == State.ACTIVE
        }
        if (!active || ws == null) return
        awaitingPong.set(true)
        val sent = ws.send("""{"type":"ping"}""")
        if (!sent) {
            reconnectAfterHeartbeatFailure()
            return
        }
        pongJob?.cancel()
        pongJob = scope.launch {
            delay(HEARTBEAT_TIMEOUT_MS)
            if (awaitingPong.get()) {
                reconnectAfterHeartbeatFailure()
            }
        }
    }

    private fun onPong() {
        if (!awaitingPong.compareAndSet(true, false)) return
        pongJob?.cancel()
        pongJob = null
    }

    private fun reconnectAfterHeartbeatFailure() {
        val active = synchronized(lock) { state == State.ACTIVE }
        if (!active) return
        teardownSocket()
        scheduleReconnect()
    }

    private fun clearHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        pongJob?.cancel()
        pongJob = null
        awaitingPong.set(false)
    }

    private fun teardownSocket() {
        clearHeartbeat()
        val ws: WebSocket?
        synchronized(lock) {
            ws = socket
            socket = null
            authenticatedSocket = null
        }
        try {
            ws?.close(1000, "teardown")
        } catch (_: Exception) {
        }
    }

    private fun cancelTaskRetry(taskId: String? = null) {
        if (taskId == null) {
            taskRetryJobs.values.forEach { it.cancel() }
            taskRetryJobs.clear()
        } else {
            taskRetryJobs.remove(taskId)?.cancel()
        }
    }

    private enum class State { IDLE, ACTIVE, PAUSED }

    companion object {
        private const val RECONNECT_BASE_MS = 1_000L
        private const val RECONNECT_CAP_MS = 30_000L
        private const val RECONNECT_MAX_EXPONENT = 6
        private const val HEARTBEAT_INTERVAL_MS = 25_000L
        private const val HEARTBEAT_TIMEOUT_MS = 10_000L
        private const val TASK_SUBSCRIBE_RETRY_MS = 5_000L

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .pingInterval(0, TimeUnit.SECONDS)
            .build()
    }
}
