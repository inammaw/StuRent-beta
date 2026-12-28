package com.cambuzz.app

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.cambuzz.app.data.ApiClient
import com.cambuzz.app.data.AppState
import com.cambuzz.app.data.NotifyCenter
import com.cambuzz.app.data.RealtimeChat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * Keeps CamBuzz alerts working while the app is closed.
 *
 * It runs as a foreground service with a small ongoing notice. A Realtime socket
 * wakes it at once for each new message, and a 15 second read stays as the fallback.
 * A phone notification is posted for each new message or alert.
 * It stops on sign-out, on account deletion, or when notifications are turned off.
 */
class AlertService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val api by lazy { ApiClient(this) }
    private val realtime = RealtimeChat { runCatching { api.refreshIfNeeded() }; api.accessToken }
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val realtimeCallbacks = object : RealtimeChat.Callbacks {
        override fun onRow(eventType: String, row: JSONObject) {
            // A new row or read tick may change the alerts. Check now instead of waiting.
            wake.trySend(Unit)
        }

        override fun onStatus(connected: Boolean) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        NotifyCenter.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = NotifyCenter.serviceNotification(this)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (job == null) {
            job = scope.launch {
                while (isActive) {
                    // Sleep until a Realtime row arrives or the 15 second fallback tick.
                    withTimeoutOrNull(15_000) { wake.receive() }
                    try {
                        if (!api.signedIn) break
                        val prefs = getSharedPreferences("cambuzz_prefs", MODE_PRIVATE)
                        if (!prefs.getBoolean("notifications", true)) break
                        val state = api.loadState()
                        if (state.enroll) break
                        // Keep the Realtime socket open in the background, so alerts arrive at once.
                        realtime.connect(state.me, roomsOf(state), realtimeCallbacks)
                        NotifyCenter.process(
                            applicationContext,
                            state,
                            prefs.getInt("lead", 30),
                            false,
                            null,
                            null,
                            prefs.getBoolean("campusAlerts", true),
                            prefs.getBoolean("clubAlerts", true),
                            prefs.getBoolean("marketAlerts", true),
                        )
                    } catch (_: Exception) {
                        // Offline or a short network error: try again on the next tick.
                    }
                }
                realtime.stop()
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun roomsOf(state: AppState): List<String> {
        val ids = LinkedHashSet<String>()
        for (p in state.posts) {
            if (p.kind == "Clubs" && (p.owner == state.me || state.marks.any { it.uid == state.me && it.post == p.id && it.kind == "join" })) ids.add(p.id)
        }
        for (m in state.marks) if (m.uid == state.me && m.role == "leader") ids.add(m.post)
        return ids.toList()
    }

    override fun onDestroy() {
        running = false
        realtime.stop()
        job?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 4201

        @Volatile
        private var running = false

        fun start(context: Context) {
            if (running) return
            try {
                ContextCompat.startForegroundService(context, Intent(context, AlertService::class.java))
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, AlertService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
