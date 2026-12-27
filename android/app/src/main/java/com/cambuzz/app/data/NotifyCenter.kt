package com.cambuzz.app.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cambuzz.app.MainActivity
import com.cambuzz.app.R
import org.json.JSONArray

/**
 * Builds phone notifications for new messages and campus alerts.
 *
 * Alerts are found by comparing the latest campus state with the alert keys already seen.
 * The first run for an account only saves a baseline, so old items do not alert.
 * The same key store is shared by the app and the background alert service, so the
 * student never gets the same alert twice.
 */
object NotifyCenter {
    const val CHANNEL_MESSAGES = "messages"
    const val CHANNEL_CAMPUS = "campus"
    const val CHANNEL_SERVICE = "alerts_service"
    private const val PREFS = "cambuzz_notify"
    private const val KEY_KEYS = "alert_keys"
    private const val KEY_INIT = "alert_init_user"

    data class Alert(
        val key: String,
        val channel: String,
        val title: String,
        val text: String,
        val time: Long,
        val nav: String,
        val peer: String? = null,
        val room: String? = null,
        val post: String? = null,
    )

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val messages = NotificationChannel(CHANNEL_MESSAGES, "Messages", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Direct messages from classmates"
            enableVibration(true)
        }
        val campus = NotificationChannel(CHANNEL_CAMPUS, "Campus alerts", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Posts, comments, clubs, events and market requests"
        }
        val service = NotificationChannel(CHANNEL_SERVICE, "Alert service", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Keeps CamBuzz alerts running in the background"
            setShowBadge(false)
        }
        nm.createNotificationChannels(listOf(messages, campus, service))
    }

    fun allowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun reset(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun mutedOrBlocked(state: AppState, me: String, target: String?, post: String?): Boolean =
        state.activity.any { a ->
            a.actor == me && (a.kind == "mute" || a.kind == "block") &&
                (if (post != null) a.post == post && a.target == null else a.target == target && a.post == null)
        }

    private fun preview(m: Message): String {
        val text = when {
            !m.announcement.isNullOrEmpty() -> m.announcement
            m.audio != null -> "Voice message"
            m.document != null -> "PDF document"
            m.image != null -> "Photo"
            else -> m.body
        }
        return text.ifBlank { "New message" }.take(140)
    }

    private fun labels(state: AppState, leadMinutes: Int): List<Alert> {
        val me = state.me
        val out = mutableListOf<Alert>()
        val postsById = state.posts.associateBy { it.id }
        val myPosts = state.posts.filter { it.owner == me }
        // Direct and group messages.
        for (m in state.messages) {
            if (m.sender == me) continue
            if (m.club != null) {
                if (mutedOrBlocked(state, me, null, m.club)) continue
                val room = postsById[m.club] ?: continue
                val body = if (!m.announcement.isNullOrEmpty()) m.announcement else preview(m)
                out.add(Alert("room:" + m.id, CHANNEL_CAMPUS, room.title, state.name(m.sender) + ": " + body, m.time, "room", room = m.club))
            } else if (m.recipient == me && !m.seen) {
                if (mutedOrBlocked(state, me, m.sender, null)) continue
                if (state.person(m.sender) == null) continue
                out.add(Alert("dm:" + m.id, CHANNEL_MESSAGES, state.name(m.sender), preview(m), m.time, "dm", peer = m.sender))
            }
        }
        // New campus posts by other students.
        for (p in state.posts) {
            if (p.owner == me || p.privateGroup) continue
            out.add(Alert("post:" + p.id, CHANNEL_CAMPUS, p.title, p.kind + " · " + state.name(p.owner), p.created, "post", post = p.id))
        }
        // Comments on my posts.
        for (a in state.activity) {
            if (a.kind != "comment" || a.actor == me) continue
            val p = myPosts.firstOrNull { it.id == a.post } ?: continue
            val t = parseIso(a.createdAt)
            out.add(Alert("comment:" + a.id, CHANNEL_CAMPUS, "New comment on " + p.title, state.name(a.actor) + ": " + a.body.take(120), t, "post", post = p.id))
        }
        // RSVP, join and approval requests on my posts.
        for (m in state.marks) {
            if (m.uid == me || m.kind !in listOf("going", "join", "pending")) continue
            val p = myPosts.firstOrNull { it.id == m.post } ?: continue
            val verb = when (m.kind) {
                "going" -> " RSVP’d to "
                "join" -> " joined "
                else -> " requested access to "
            }
            out.add(Alert("mark:" + m.post + ":" + m.uid + ":" + m.kind, CHANNEL_CAMPUS, state.name(m.uid) + verb + p.title, p.kind, m.time, "post", post = p.id))
        }
        // Marketplace requests on my listings, and updates to my own requests.
        for (r in state.requests) {
            val p = postsById[r.postId] ?: continue
            val t = parseIso(r.updatedAt ?: r.createdAt)
            if (p.owner == me && r.requesterId != me && r.status == "pending") {
                out.add(Alert("req:" + r.id + ":" + r.status, CHANNEL_CAMPUS, "New request · " + p.title, state.name(r.requesterId) + " sent a request", t, "post", post = p.id))
            } else if (r.requesterId == me && r.status != "pending" && r.status != "cancelled") {
                val detail = if (r.status == "accepted") "accepted" else r.status
                out.add(Alert("reqr:" + r.id + ":" + r.status, CHANNEL_CAMPUS, "Request " + detail + " · " + p.title, state.name(p.owner) + " answered your request", t, "post", post = p.id))
            }
        }
        // Cancelled events I am going to, and event reminders.
        val now = System.currentTimeMillis()
        for (p in state.posts) {
            if (p.kind != "Events") continue
            val going = state.marks.any { it.uid == me && it.post == p.id && it.kind == "going" }
            if (p.iv("status") == "Cancelled" && going) {
                val t = parseIso(p.iv("cancelledAt")).takeIf { it > 0 } ?: p.created
                out.add(Alert("cancel:" + p.id + ":" + t, CHANNEL_CAMPUS, "Event cancelled", p.title, t, "post", post = p.id))
            }
            val reminder = state.activity.any { it.actor == me && it.kind == "reminder" && it.post == p.id }
            if (reminder && p.iv("status") != "Cancelled" && p.start - leadMinutes * 60000L <= now && p.start > now - 3600000L) {
                out.add(Alert("remind:" + p.id + ":" + p.start, CHANNEL_CAMPUS, "Starting soon", p.title, now, "post", post = p.id))
            }
        }
        return out
    }

    @Synchronized
    fun process(
        context: Context,
        state: AppState,
        leadMinutes: Int,
        appVisible: Boolean,
        activePeer: String?,
        activeRoom: String?,
        campusAlerts: Boolean = true,
        clubAlerts: Boolean = true,
        marketAlerts: Boolean = true,
    ) {
        if (!allowed(context)) return
        ensureChannels(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val postsById = state.posts.associateBy { it.id }
        // Same switches as the web Settings page: each alert group can be turned off.
        val alerts = labels(state, leadMinutes).filter { a ->
            when {
                a.channel == CHANNEL_MESSAGES -> true
                a.nav == "room" -> clubAlerts
                else -> when (a.post?.let { postsById[it]?.kind }) {
                    "Market" -> marketAlerts
                    "Clubs" -> clubAlerts
                    "Hive" -> campusAlerts
                    else -> true
                }
            }
        }
        val keys = readKeys(prefs)
        if (prefs.getString(KEY_INIT, null) != state.me) {
            // First run for this account: remember current items, do not alert for old ones.
            writeKeys(prefs, alerts.map { it.key }.takeLast(400))
            prefs.edit().putString(KEY_INIT, state.me).apply()
            return
        }
        val known = LinkedHashSet(keys)
        val fresh = alerts.filter { it.key !in known }
        if (fresh.isEmpty()) return
        val now = System.currentTimeMillis()
        var sent = 0
        for (a in fresh.sortedByDescending { it.time }) {
            known.add(a.key)
            // Do not alert for a chat that is already open on screen.
            if (appVisible && a.nav == "dm" && a.peer != null && a.peer == activePeer) continue
            if (appVisible && a.nav == "room" && a.room != null && a.room == activeRoom) continue
            if (a.channel == CHANNEL_CAMPUS) {
                if (a.time in 1 until now - 24 * 3600_000L) continue
                if (sent >= 5) continue
            }
            post(context, a)
            sent += 1
        }
        writeKeys(prefs, known.toList().takeLast(400))
    }

    /** Posts the ongoing alert-service notice. */
    fun serviceNotification(context: Context): android.app.Notification {
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(context, 1, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("CamBuzz alerts are on")
            .setContentText("Messages and campus alerts will show here.")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(pending)
            .build()
    }

    private fun post(context: Context, a: Alert) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("alert_nav", a.nav)
            a.peer?.let { putExtra("alert_peer", it) }
            a.room?.let { putExtra("alert_room", it) }
            a.post?.let { putExtra("alert_post", it) }
        }
        val pending = PendingIntent.getActivity(
            context, a.key.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, a.channel)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(a.title)
            .setContentText(a.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(a.text))
            .setAutoCancel(true)
            .setContentIntent(pending)
        if (a.channel == CHANNEL_MESSAGES) {
            builder.setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
        } else {
            builder.setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setDefaults(NotificationCompat.DEFAULT_SOUND)
        }
        try {
            NotificationManagerCompat.from(context).notify(a.key.hashCode(), builder.build())
        } catch (_: SecurityException) {
        }
    }

    private fun readKeys(prefs: android.content.SharedPreferences): List<String> {
        val raw = prefs.getString(KEY_KEYS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<String>()
            for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotEmpty() }?.let { out.add(it) }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeKeys(prefs: android.content.SharedPreferences, keys: List<String>) {
        prefs.edit().putString(KEY_KEYS, JSONArray(keys).toString()).apply()
    }
}
