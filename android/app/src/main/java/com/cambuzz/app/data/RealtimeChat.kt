package com.cambuzz.app.data

import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Small Supabase Realtime (Phoenix) client for chat rows.
 * It keeps one WebSocket open in the foreground and reconnects quietly.
 * The 2 second thread poll stays as the fallback when this socket is down.
 */
class RealtimeChat(private val tokenProvider: () -> String?) {
    interface Callbacks {
        fun onRow(eventType: String, row: JSONObject)
        fun onStatus(connected: Boolean)
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private val main = Handler(Looper.getMainLooper())
    private val timer = Executors.newSingleThreadScheduledExecutor()
    private val lock = Any()
    private val topic = "realtime:cambuzz-chat"
    private var socket: WebSocket? = null
    private var heartbeat: ScheduledFuture<*>? = null
    private var reconnect: ScheduledFuture<*>? = null
    private var ref = 0
    @Volatile private var running = false
    @Volatile private var paused = false
    private var uid: String? = null
    private var rooms: List<String> = emptyList()
    private var callbacks: Callbacks? = null

    fun connect(uid: String, rooms: List<String>, callbacks: Callbacks) {
        val changed: Boolean
        synchronized(lock) {
            changed = !running || this.uid != uid || this.rooms != rooms || this.callbacks !== callbacks
            this.uid = uid
            this.rooms = rooms
            this.callbacks = callbacks
            running = true
            paused = false
        }
        if (changed || socket == null) {
            closeSocket(false)
            open()
        }
    }

    fun pause() {
        synchronized(lock) { paused = true }
        closeSocket(true)
    }

    fun resume() {
        synchronized(lock) {
            if (!running || !paused) return
            paused = false
        }
        if (socket == null) open()
    }

    fun stop() {
        synchronized(lock) {
            running = false
            paused = false
            uid = null
            rooms = emptyList()
            callbacks = null
        }
        closeSocket(true)
    }

    private fun open() {
        val targetUid: String
        val targetRooms: List<String>
        synchronized(lock) {
            if (!running || paused) return
            targetUid = uid ?: return
            targetRooms = rooms
        }
        val token = try {
            tokenProvider()
        } catch (_: Exception) {
            null
        }
        if (token.isNullOrEmpty()) {
            scheduleReconnect()
            return
        }
        val url = ApiClient.SUPABASE_URL.replaceFirst("https://", "wss://") +
            "/realtime/v1/websocket?apikey=" + ApiClient.SUPABASE_KEY + "&vsn=1.0.0"
        val ws = http.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val ok = synchronized(lock) { running && !paused }
                if (!ok) {
                    webSocket.close(1000, "bye")
                    return
                }
                sendJoin(webSocket, targetUid, targetRooms, token)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handle(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                handleDown(webSocket)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleDown(webSocket)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }
        })
        synchronized(lock) {
            if (!running || paused) {
                ws.close(1000, "bye")
                return
            }
            socket = ws
        }
    }

    private fun nextRef(): String = synchronized(lock) {
        ref += 1
        ref.toString()
    }

    private fun sendJoin(ws: WebSocket, uid: String, rooms: List<String>, token: String) {
        try {
            val changes = JSONArray()
            fun add(event: String, filter: String) {
                changes.put(
                    JSONObject()
                        .put("event", event)
                        .put("schema", "public")
                        .put("table", "messages")
                        .put("filter", filter),
                )
            }
            for (event in listOf("INSERT", "UPDATE")) {
                add(event, "recipient_id=eq.$uid")
                add(event, "sender_id=eq.$uid")
                if (rooms.isNotEmpty()) add(event, "club_id=in.(${rooms.joinToString(",")})")
            }
            val payload = JSONObject()
                .put(
                    "config",
                    JSONObject()
                        .put("postgres_changes", changes)
                        .put("broadcast", JSONObject().put("ack", false).put("self", false))
                        .put("presence", JSONObject().put("key", ""))
                        .put("private", false),
                )
                .put("access_token", token)
            val join = JSONObject()
                .put("topic", topic)
                .put("event", "phx_join")
                .put("payload", payload)
                .put("ref", nextRef())
            ws.send(join.toString())
        } catch (_: Exception) {
            handleDown(ws)
        }
    }

    private fun startHeartbeat(ws: WebSocket) {
        heartbeat?.cancel(false)
        heartbeat = timer.scheduleAtFixedRate({
            try {
                ws.send(
                    JSONObject()
                        .put("topic", "phoenix")
                        .put("event", "heartbeat")
                        .put("payload", JSONObject())
                        .put("ref", nextRef())
                        .toString(),
                )
            } catch (_: Exception) {
            }
        }, 20, 20, TimeUnit.SECONDS)
    }

    private fun handle(text: String) {
        val o = try {
            JSONObject(text)
        } catch (_: Exception) {
            return
        }
        when (o.optString("event")) {
            "postgres_changes" -> {
                val data = o.optJSONObject("payload")?.optJSONObject("data") ?: return
                if (data.optString("table") != "messages") return
                val type = data.optString("eventType")
                val row = if (type == "DELETE") data.optJSONObject("old")
                else data.optJSONObject("new") ?: return
                val cb = callbacks ?: return
                main.post { cb.onRow(type, row) }
            }
            "phx_reply" -> {
                val status = o.optJSONObject("payload")?.optString("status")
                if (status == "ok") {
                    socket?.let { startHeartbeat(it) }
                    notifyStatus(true)
                } else if (status == "error") {
                    closeSocket(true)
                    scheduleReconnect()
                }
            }
            "phx_error" -> {
                closeSocket(true)
                scheduleReconnect()
            }
        }
    }

    private fun handleDown(ws: WebSocket) {
        val current = synchronized(lock) {
            if (socket === ws) {
                socket = null
                true
            } else false
        }
        if (!current) return
        heartbeat?.cancel(false)
        heartbeat = null
        notifyStatus(false)
        scheduleReconnect()
    }

    private fun scheduleReconnect() {
        synchronized(lock) {
            if (!running || paused || reconnect?.isDone == false) return
            reconnect = timer.schedule({
                synchronized(lock) { reconnect = null }
                if (running && !paused) open()
            }, 2500, TimeUnit.MILLISECONDS)
        }
    }

    private fun closeSocket(notify: Boolean) {
        heartbeat?.cancel(false)
        heartbeat = null
        val ws = synchronized(lock) {
            val s = socket
            socket = null
            s
        }
        if (notify) notifyStatus(false)
        try {
            ws?.close(1000, "bye")
        } catch (_: Exception) {
        }
    }

    private fun notifyStatus(up: Boolean) {
        val cb = callbacks ?: return
        main.post { cb.onStatus(up) }
    }
}
