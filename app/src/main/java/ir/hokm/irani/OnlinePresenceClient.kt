package ir.hokm.irani

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Private Supabase Realtime presence connection for a single match.
 * Presence carries identity/display information only; room seats are always
 * reloaded from the authenticated private-lobby endpoint.
 */
internal class OnlinePresenceClient(
    private val lobby: OnlineLobbyClient,
    private val onStatus: (String) -> Unit,
    private val onPresenceChanged: () -> Unit
) {
    private val scheduler: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val stopped = AtomicBoolean(false)
    private val refs = AtomicLong(1L)
    @Volatile private var socket: WebSocket? = null
    @Volatile private var matchId: String = ""
    @Volatile private var userId: String = ""
    @Volatile private var displayName: String = ""
    @Volatile private var joined = false
    @Volatile private var retrySeconds = 2L
    @Volatile private var heartbeatTask: ScheduledFuture<*>? = null

    fun start(matchId: String) {
        if (!matchId.matches(Regex("[0-9a-fA-F-]{36}"))) {
            onStatus("شناسه اتاق نامعتبر است")
            return
        }
        this.matchId = matchId
        scheduler.execute { connect() }
    }

    private fun connect() {
        if (stopped.get()) return
        try {
            val credentials = lobby.realtimeCredentials()
            userId = credentials.userId
            displayName = credentials.displayName
            if (userId.isBlank()) throw IllegalStateException("شناسه کاربر در نشست موجود نیست")

            val wsBase = lobby.realtimeWebSocketUrl()
            val key = URLEncoder.encode(lobby.realtimePublishableKey(), "UTF-8")
            val url = "$wsBase/realtime/v1/websocket?apikey=$key&vsn=1.0.0"
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${credentials.accessToken}")
                .build()
            joined = false
            onStatus("در حال اتصال…")
            socket = http.newWebSocket(request, listener(credentials.accessToken))
        } catch (error: Exception) {
            onStatus(error.message ?: "اتصال آنلاین ناموفق بود")
            scheduleReconnect()
        }
    }

    private fun listener(accessToken: String) = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            if (stopped.get()) {
                webSocket.close(1000, "room closed")
                return
            }
            val ref = refs.getAndIncrement().toString()
            val payload = JSONObject()
                .put("config", JSONObject()
                    .put("broadcast", JSONObject().put("ack", false).put("self", false))
                    .put("presence", JSONObject().put("key", userId))
                    .put("private", true))
                .put("access_token", accessToken)
            webSocket.send(JSONObject()
                .put("topic", topic())
                .put("event", "phx_join")
                .put("payload", payload)
                .put("ref", ref)
                .put("join_ref", ref)
                .toString())
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val frame = runCatching { JSONObject(text) }.getOrNull() ?: return
            when (frame.optString("event")) {
                "phx_reply" -> {
                    val payload = frame.optJSONObject("payload") ?: return
                    if (payload.optString("status") == "ok" && !joined) {
                        joined = true
                        retrySeconds = 2L
                        startHeartbeats(webSocket, frame.optString("join_ref"))
                        onStatus("متصل")
                        val track = JSONObject()
                            .put("event", "track")
                            .put("payload", JSONObject()
                                .put("user_id", userId)
                                .put("display_name", displayName))
                        webSocket.send(JSONObject()
                            .put("topic", topic())
                            .put("event", "presence")
                            .put("payload", track)
                            .put("ref", refs.getAndIncrement().toString())
                            .put("join_ref", frame.optString("join_ref"))
                            .toString())
                        onPresenceChanged()
                    } else if (payload.optString("status") != "ok") {
                        onStatus("اجازه ورود به کانال داده نشد")
                        webSocket.close(1008, "private channel authorization failed")
                    }
                }
                "presence_state", "presence_diff" -> onPresenceChanged()
                "phx_error", "phx_close" -> {
                    joined = false
                    heartbeatTask?.cancel(true)
                    onStatus("ارتباط اتاق قطع شد؛ تلاش مجدد…")
                    webSocket.close(1011, "rejoin private channel")
                }
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(code, reason)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            joined = false
            heartbeatTask?.cancel(true)
            if (!stopped.get()) scheduleReconnect()
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            joined = false
            heartbeatTask?.cancel(true)
            if (!stopped.get()) {
                onStatus("ارتباط ناپایدار؛ تلاش مجدد…")
                scheduleReconnect()
            }
        }
    }

    private fun startHeartbeats(webSocket: WebSocket, joinRef: String) {
        heartbeatTask?.cancel(true)
        heartbeatTask = scheduler.scheduleAtFixedRate({
            if (!stopped.get() && joined) {
                webSocket.send(JSONObject()
                    .put("topic", "phoenix")
                    .put("event", "heartbeat")
                    .put("payload", JSONObject())
                    .put("ref", refs.getAndIncrement().toString())
                    .put("join_ref", JSONObject.NULL)
                    .toString())
            }
        }, 25L, 25L, TimeUnit.SECONDS)
    }

    private fun scheduleReconnect() {
        if (stopped.get()) return
        val delay = retrySeconds.coerceAtMost(30L)
        retrySeconds = (retrySeconds * 2L).coerceAtMost(30L)
        scheduler.schedule({ connect() }, delay, TimeUnit.SECONDS)
    }

    private fun topic() = "realtime:match:$matchId"

    fun stop() {
        if (!stopped.compareAndSet(false, true)) return
        joined = false
        heartbeatTask?.cancel(true)
        socket?.close(1000, "room closed")
        socket = null
        scheduler.shutdownNow()
        http.dispatcher.executorService.shutdown()
        http.connectionPool.evictAll()
    }
}
