package com.cambuzz.app

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.cambuzz.app.data.ApiClient
import com.cambuzz.app.data.NotifyCenter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Keeps CamBuzz alerts working while the app is closed.
 *
 * It runs as a foreground service with a small ongoing notice, reads the campus state
 * every 15 seconds and posts a phone notification for each new message or alert.
 * It stops on sign-out, on account deletion, or when notifications are turned off.
 */
class AlertService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val api by lazy { ApiClient(this) }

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
                    delay(15_000)
                    try {
                        if (!api.signedIn) break
                        val prefs = getSharedPreferences("cambuzz_prefs", MODE_PRIVATE)
                        if (!prefs.getBoolean("notifications", true)) break
                        val state = api.loadState()
                        if (state.enroll) break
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
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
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
