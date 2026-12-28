package com.cambuzz.app

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cambuzz.app.data.Activity
import com.cambuzz.app.data.Admission
import com.cambuzz.app.data.ApiClient
import com.cambuzz.app.data.ApiException
import com.cambuzz.app.data.AppState
import com.cambuzz.app.data.Entry
import com.cambuzz.app.data.ImageUtil
import com.cambuzz.app.data.MarketRequest
import com.cambuzz.app.data.Message
import com.cambuzz.app.data.NotifyCenter
import com.cambuzz.app.data.Post
import com.cambuzz.app.data.RealtimeChat
import com.cambuzz.app.data.UploadFile
import com.cambuzz.app.data.arr
import com.cambuzz.app.data.isoNow
import com.cambuzz.app.data.obj
import com.cambuzz.app.data.parseIso
import com.cambuzz.app.data.parseMessage
import com.cambuzz.app.data.str
import com.cambuzz.app.data.stringMap
import com.cambuzz.app.data.stringMapToJson
import com.cambuzz.app.data.bool
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

sealed interface Route {
    data class Tab(val page: String) : Route
    data class PostDetail(val id: String) : Route
    data class ClubPage(val id: String) : Route
    data class Profile(val id: String) : Route
    data class Chat(val peer: String? = null, val room: String? = null) : Route
    data class Compose(val kind: String, val board: String = "", val editing: String? = null) : Route
    data class Desk(val tab: String = "") : Route
    data object EditProfile : Route
    data object Settings : Route
    data object Alerts : Route
    data object ChangePassword : Route
    data object Admin : Route
    data object Platform : Route
}

data class Reaction(val message: String, val student: String, val emoji: String)
data class PollVote(val student: String, val choice: String)
private data class AlertTarget(val nav: String, val peer: String?, val room: String?, val post: String?)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val api = ApiClient(app)
    private val prefs = app.getSharedPreferences("cambuzz_prefs", Context.MODE_PRIVATE)

    // ---------- App-wide state ----------
    var phase by mutableStateOf(if (api.signedIn) "loading" else "welcome") // loading | welcome | registration | main
        private set
    var state by mutableStateOf<AppState?>(null)
        private set
    var admission by mutableStateOf<Admission?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var notice by mutableStateOf<String?>(null)
    var feedback by mutableStateOf("")
    var syncWarning by mutableStateOf<String?>(null)
        private set
    var pendingEmail by mutableStateOf("")
    var googleAvailable by mutableStateOf(true)
        private set
    private var otpSignup = false
    var canManage by mutableStateOf(false)
        private set

    // ---------- Navigation ----------
    var route by mutableStateOf<Route>(Route.Tab("Hive"))
        private set
    var stack by mutableStateOf<List<Route>>(emptyList())
        private set
    var activeThread by mutableStateOf<String?>(null)
        private set
    var historyDepth by mutableStateOf(60)
        private set
    var foreground by mutableStateOf(true)
        private set
    var archived by mutableStateOf(prefs.getStringSet("archived", emptySet())?.toSet() ?: emptySet())
        private set

    // ---------- Device preferences ----------
    var theme by mutableStateOf(prefs.getString("appearance", null) ?: "System")
        private set
    var readAlerts by mutableStateOf(prefs.getStringSet("readAlerts", emptySet())?.toSet() ?: emptySet())
        private set
    var pins by mutableStateOf(prefs.getStringSet("pins", emptySet())?.toSet() ?: emptySet())
        private set
    var lead by mutableStateOf(prefs.getInt("lead", 30))
        private set
    var marketMode by mutableStateOf(prefs.getString("marketMode", null) ?: "Buy")
        private set
    var marketSort by mutableStateOf("Newest")
    var eventView by mutableStateOf("Upcoming")
    var feedTab by mutableStateOf("Latest")
    var seenIntro by mutableStateOf(prefs.getBoolean("seenIntro", false))
        private set
    var notificationsOn by mutableStateOf(prefs.getBoolean("notifications", true))
        private set
    var notificationsAsked by mutableStateOf(prefs.getBoolean("notificationsAsked", false))
        private set
    var sendEnter by mutableStateOf(prefs.getBoolean("sendEnter", true))
        private set
    var previews by mutableStateOf(prefs.getBoolean("previews", true))
        private set
    var badges by mutableStateOf(prefs.getBoolean("badges", true))
        private set
    var compactInbox by mutableStateOf(prefs.getBoolean("compact", false))
        private set
    var campusAlerts by mutableStateOf(prefs.getBoolean("campusAlerts", true))
        private set
    var clubAlerts by mutableStateOf(prefs.getBoolean("clubAlerts", true))
        private set
    var marketAlerts by mutableStateOf(prefs.getBoolean("marketAlerts", true))
        private set
    private var pendingAlert: AlertTarget? = null

    // ---------- Private study entries and live helpers ----------
    var entries by mutableStateOf<List<Entry>>(emptyList())
        private set
    var entriesProblem by mutableStateOf<String?>(null)
    var reactions by mutableStateOf<List<Reaction>>(emptyList())
    var pollVotes by mutableStateOf<Map<String, List<PollVote>>>(emptyMap())
        private set
    private var refreshJob: Job? = null
    private var entriesJob: Job? = null
    private var threadSyncing = false
    var realtimeConnected by mutableStateOf(false)
        private set
    private val realtime = RealtimeChat { runCatching { api.refreshIfNeeded() }; api.accessToken }
    private val realtimeCallbacks = object : RealtimeChat.Callbacks {
        override fun onRow(eventType: String, row: JSONObject) { onRealtimeRow(eventType, row) }
        override fun onStatus(connected: Boolean) { realtimeConnected = connected }
    }
    private data class PendingMobileSend(
        val id: String,
        val body: String,
        val peer: String?,
        val room: String?,
        val reply: String?,
        val attachmentUri: Uri? = null,
        val voice: File? = null,
    )
    private val pendingSends = LinkedHashMap<String, PendingMobileSend>()

    init {
        start()
        viewModelScope.launch {
            val ok = runCatching { withContext(Dispatchers.IO) { api.googleProviderEnabled() } }.getOrDefault(true)
            googleAvailable = ok
        }
    }

    private fun start() {
        viewModelScope.launch {
            if (!api.signedIn) {
                phase = "welcome"
            } else {
                // Show the campus data saved on the phone at once, then sync in the background.
                val cached = withContext(Dispatchers.IO) { api.loadCachedState() }
                if (cached != null) {
                    state = cached
                    phase = "main"
                    loadEntries()
                    startAutoRefresh()
                }
                perform { doConnect() }
            }
        }
    }

    // ---------- Helpers ----------
    fun clearError() {
        error = null
    }

    fun clearNotice() {
        notice = null
    }

    fun consumeIntent() {
        seenIntro = true
        prefs.edit().putBoolean("seenIntro", true).apply()
    }

    /**
     * Runs a suspend action on the view model scope. UI screens call this instead of
     * launching on their own composition scope, because that scope is cancelled as
     * soon as the screen leaves (for example when sign-in switches to the campus).
     */
    fun launchApp(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Please retry."
            }
        }
    }

    /** Runs one background request for admin screens and returns the result on the main thread. */
    fun <T> task(
        onError: (String) -> Unit,
        block: suspend () -> T,
        onDone: (T) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { block() }
                onDone(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e.message ?: "Could not complete the action. Check your connection and access.")
            }
        }
    }

    private fun launchAction(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Please retry."
            } finally {
                busy = false
            }
        }
    }

    private suspend fun perform(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        try {
            block()
        } catch (e: CancellationException) {
            // The caller stopped the action. Never show this as a user error.
            if (phase == "loading") phase = "welcome"
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Please retry."
            if (phase == "loading") phase = "welcome"
        } finally {
            busy = false
        }
    }

    fun onForeground() {
        foreground = true
        startAlertServiceIfNeeded()
        if (phase == "main" && api.signedIn) {
            realtime.resume()
            syncRealtime()
        }
        if (phase == "main" && api.signedIn && !busy && !refreshing) {
            viewModelScope.launch {
                try {
                    refresh(silent = true)
                    syncWarning = null
                } catch (_: CancellationException) {
                } catch (_: Exception) {
                }
            }
        }
    }

    fun onBackground() {
        foreground = false
        realtime.pause()
    }

    // ---------- Phone notifications ----------
    fun markNotificationsAsked() {
        notificationsAsked = true
        prefs.edit().putBoolean("notificationsAsked", true).apply()
    }

    fun onNotificationPermission(granted: Boolean) {
        if (granted) {
            notificationsOn = true
            prefs.edit().putBoolean("notifications", true).apply()
            startAlertServiceIfNeeded()
        } else {
            notice = "Notifications are off. Turn them on in phone settings for CamBuzz."
        }
    }

    fun setNotificationsEnabled(on: Boolean) {
        notificationsOn = on
        prefs.edit().putBoolean("notifications", on).apply()
        val ctx = getApplication<Application>()
        if (!on) {
            AlertService.stop(ctx)
            return
        }
        if (!NotifyCenter.allowed(ctx)) {
            notice = "Allow notifications for CamBuzz in phone settings."
            return
        }
        startAlertServiceIfNeeded()
    }

    fun startAlertServiceIfNeeded() {
        val ctx = getApplication<Application>()
        if (!api.signedIn || phase != "main" || !notificationsOn || !NotifyCenter.allowed(ctx)) return
        AlertService.start(ctx)
    }

    /** Opens the chat or post that the tapped notification points to. */
    fun handleNotificationIntent(nav: String, peer: String?, room: String?, post: String?) {
        pendingAlert = AlertTarget(nav, peer, room, post)
        applyPendingAlert()
    }

    private fun applyPendingAlert() {
        val a = pendingAlert ?: return
        if (phase != "main") return
        val s = state ?: return
        pendingAlert = null
        when (a.nav) {
            "dm" -> if (a.peer != null && s.people.any { it.id == a.peer }) openChat(peer = a.peer) else go(Route.Alerts)
            "room" -> if (a.room != null) openChat(room = a.room) else go(Route.Alerts)
            "post" -> {
                val p = s.posts.firstOrNull { it.id == a.post }
                if (p != null) openPost(p) else go(Route.Alerts)
            }
            else -> go(Route.Alerts)
        }
    }

    private fun notifyFromState(s: AppState) {
        val ctx = getApplication<Application>()
        val visible = foreground
        val chat = route as? Route.Chat
        val leadMinutes = lead
        viewModelScope.launch(Dispatchers.IO) {
            try {
                NotifyCenter.process(ctx, s, leadMinutes, visible, chat?.peer, chat?.room, campusAlerts, clubAlerts, marketAlerts)
            } catch (_: Exception) {
            }
        }
    }

    fun retryConnect() {
        launchAction { doConnect() }
    }

    // ---------- Navigation ----------
    fun go(r: Route) {
        if (!sameRoute(route, r)) stack = stack + route
        route = r
        error = null
        notice = null
    }

    private fun sameRoute(a: Route, b: Route): Boolean = a == b

    fun tab(page: String) {
        if (route is Route.Chat) resetChat()
        stack = emptyList()
        route = Route.Tab(page)
        error = null
        notice = null
    }

    fun back(): Boolean {
        if (stack.isEmpty()) return false
        val current = route
        route = stack.last()
        stack = stack.dropLast(1)
        if (current is Route.Chat && route !is Route.Chat) resetChat()
        error = null
        notice = null
        return true
    }

    private fun resetChat() {
        activeThread = null
        historyDepth = 60
        reactions = emptyList()
    }

    fun openPost(p: Post) {
        when {
            p.privateGroup -> openChat(room = p.id)
            p.kind == "Clubs" -> go(Route.ClubPage(p.id))
            else -> go(Route.PostDetail(p.id))
        }
    }

    fun openClub(p: Post) = go(Route.ClubPage(p.id))

    fun openProfile(id: String) = go(Route.Profile(id))

    fun openChat(peer: String? = null, room: String? = null) {
        activeThread = peer ?: room
        historyDepth = 60
        reactions = emptyList()
        if (route !is Route.Chat) go(Route.Chat(peer, room)) else route = Route.Chat(peer, room)
        if (peer != null) markRead(peer)
    }

    fun compose(kind: String, board: String = "", editingId: String? = null) {
        go(Route.Compose(kind, board, editingId))
    }

    // ---------- Connection and sync ----------
    private suspend fun doConnect() {
        // Keep the saved screen visible while the app syncs. Only show the loading screen on a first launch.
        val fromCache = state != null && phase == "main"
        if (!fromCache) phase = "loading"
        error = null
        val claim = try {
            withContext(Dispatchers.IO) { api.rpc("claim_admin") }
        } catch (e: ApiException) {
            // Offline with saved data: keep the saved screen and sync again later.
            if (fromCache && e.status != 401) {
                syncWarning = "Could not sync. Check your connection."
                return
            }
            state = null
            phase = "welcome"
            if (e.status == 401) throw e
            throw ApiException("Unable to verify campus access. Please sign in again.")
        }
        var next = withContext(Dispatchers.IO) { api.loadAllState() }
        val claimed = claim.trim().let { it == "true" || (it.startsWith("{") && it.contains("true")) }
        if (claimed && !next.admin) next = withContext(Dispatchers.IO) { api.loadAllState() }
        if (next.enroll) {
            admission = next.admission
            state = null
            phase = "registration"
            refreshJob?.cancel()
            AlertService.stop(getApplication())
        } else {
            admission = null
            state = withLocals(next, state)
            phase = "main"
            historyDepth = 60
            activeThread = null
            if (!fromCache) {
                stack = emptyList()
                route = Route.Tab("Hive")
            }
            loadEntries()
            startAutoRefresh()
            checkPlatformAccess()
            notifyFromState(next)
            startAlertServiceIfNeeded()
            syncRealtime()
            applyPendingAlert()
        }
    }

    // Runs after the main screen is ready, so it never delays the launch screen.
    private fun checkPlatformAccess() {
        viewModelScope.launch {
            val access = try {
                withContext(Dispatchers.IO) { api.rpc("platform_access") }
            } catch (_: Exception) {
                null
            }
            canManage = access != null && (access.trim() == "true" || access.trim().startsWith("true"))
        }
    }

    private fun startAutoRefresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            while (isActive) {
                delay(25_000)
                // Only sync while the app is visible and the user is signed in.
                if (foreground && phase == "main" && !busy && !refreshing && api.signedIn) {
                    try {
                        refresh(silent = true)
                        syncWarning = null
                    } catch (_: CancellationException) {
                        return@launch
                    } catch (_: Exception) {
                        // One quiet retry before telling the user about the connection.
                        if (!foreground) continue
                        delay(3_000)
                        if (!foreground || phase != "main" || busy || !api.signedIn) continue
                        try {
                            refresh(silent = true)
                            syncWarning = null
                        } catch (_: CancellationException) {
                            return@launch
                        } catch (_: Exception) {
                            if (foreground) syncWarning = "Could not sync. Check your connection."
                        }
                    }
                }
            }
        }
    }

    suspend fun refresh(silent: Boolean = false) {
        if (phase != "main") return
        if (refreshing) {
            // A silent sync never overlaps another sync. The next tick will try again.
            if (silent) return
            var waited = 0
            while (refreshing && waited < 10_000) {
                delay(100)
                waited += 100
            }
            if (refreshing) return
        }
        refreshing = true
        try {
            val thread = activeThread.takeIf { historyDepth > 60 }
            val depth = if (thread != null) historyDepth else null
            val next = withContext(Dispatchers.IO) { api.loadAllState(thread, depth) }
            if (next.enroll) {
                admission = next.admission
                state = null
                phase = "registration"
                AlertService.stop(getApplication())
            } else {
                if (state != null && next.me != state?.me) tab("Hive")
                state = withLocals(next, state)
                syncWarning = null
                if (route == Route.Admin && !next.admin) tab("Hive")
                notifyFromState(next)
                applyPendingAlert()
                syncRealtime()
            }
        } finally {
            refreshing = false
        }
    }

    fun manualRefresh() {
        launchAction { refresh() }
    }

    private suspend fun afterSave() {
        val owner = state?.me
        try {
            refresh()
        } catch (e: Exception) {
            if (owner != null && state?.me == owner) {
                syncWarning = "Saved. Reconnecting to refresh your campus…"
                viewModelScope.launch {
                    delay(1600)
                    try {
                        refresh(silent = true)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    // ---------- Authentication ----------
    suspend fun signInPassword(email: String, password: String) {
        perform {
            if (email.isBlank() || password.isEmpty()) throw ApiException("Enter your email and password.")
            withContext(Dispatchers.IO) { api.signInPassword(email.trim(), password) }
            doConnect()
        }
    }

    suspend fun signUpAccount(email: String, password: String, confirm: String): Boolean {
        var needsCode = false
        perform {
            if (!email.contains("@")) throw ApiException("Enter a valid email address.")
            if (password.length < 12) throw ApiException("Choose a password with at least 12 characters.")
            if (password != confirm) throw ApiException("Passwords do not match. Please try again.")
            val hasSession = withContext(Dispatchers.IO) { api.signUp(email.trim(), password) }
            if (hasSession) {
                doConnect()
            } else {
                needsCode = true
                otpSignup = true
                pendingEmail = email.trim()
            }
        }
        return needsCode
    }

    suspend fun requestLoginCode(email: String) {
        perform {
            if (!email.contains("@")) throw ApiException("Enter a valid email address.")
            withContext(Dispatchers.IO) { api.sendOtp(email.trim()) }
            otpSignup = false
            pendingEmail = email.trim()
        }
    }

    suspend fun resendEmailCode() {
        perform {
            val to = pendingEmail.ifEmpty { throw ApiException("Enter your email address first.") }
            withContext(Dispatchers.IO) {
                if (otpSignup) api.resendSignup(to) else api.sendOtp(to)
            }
            feedback = "New code requested. Use the latest email."
        }
    }

    suspend fun verifyEmailCode(email: String, token: String) {
        perform {
            val address = email.trim().ifEmpty { pendingEmail }
            if (address.isEmpty()) throw ApiException("Enter your email address first.")
            val code = token.trim()
            if (code.length < 6) throw ApiException("Enter the latest code from your email.")
            try {
                withContext(Dispatchers.IO) { api.verifyOtp(address, code) }
            } catch (e: ApiException) {
                throw ApiException(
                    if (e.status == 403 || e.status == 400 || (e.message ?: "").contains("expired", true) || (e.message ?: "").contains("Invalid", true))
                        "Invalid or expired code. Enter the latest code or request another."
                    else e.message ?: "Could not verify the code. Please try again."
                )
            }
            pendingEmail = ""
            doConnect()
        }
    }

    // ---------- Google sign-in (Supabase OAuth with PKCE and a deep link back) ----------
    private fun randomVerifier(): String {
        val bytes = ByteArray(48)
        java.security.SecureRandom().nextBytes(bytes)
        return android.util.Base64.encodeToString(bytes, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
    }

    private fun sha256Base64Url(input: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.US_ASCII))
        return android.util.Base64.encodeToString(digest, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
    }

    fun googleSignInUrl(): String {
        val verifier = randomVerifier()
        api.saveGoogleVerifier(verifier)
        return Uri.parse(ApiClient.SUPABASE_URL + "/auth/v1/authorize").buildUpon()
            .appendQueryParameter("provider", "google")
            .appendQueryParameter("redirect_to", ApiClient.AUTH_REDIRECT)
            .appendQueryParameter("code_challenge", sha256Base64Url(verifier))
            .appendQueryParameter("code_challenge_method", "s256")
            .build()
            .toString()
    }

    fun completeGoogleRedirect(uri: Uri) {
        viewModelScope.launch {
            // Wait for any startup check so the returned sign-in is never dropped.
            var waited = 0
            while (busy && waited < 10_000) {
                delay(100)
                waited += 100
            }
            perform {
                val fragment: Map<String, String> = uri.fragment?.split("&")?.mapNotNull { part ->
                    val i = part.indexOf('=')
                    if (i > 0) part.substring(0, i) to Uri.decode(part.substring(i + 1)) else null
                }?.toMap() ?: emptyMap()
                val errorDescription = uri.getQueryParameter("error_description") ?: fragment["error_description"]
                val errorCode = uri.getQueryParameter("error") ?: fragment["error"]
                if (!errorCode.isNullOrEmpty() || !errorDescription.isNullOrEmpty()) {
                    api.clearGoogleVerifier()
                    val detail = (errorDescription ?: errorCode ?: "").take(140)
                    val lower = "$errorCode $detail".lowercase()
                    throw ApiException(
                        when {
                            lower.contains("access_denied") || lower.contains("cancel") ->
                                "Google sign-in was cancelled. Please try again."
                            lower.contains("redirect") ->
                                "Google sign-in could not return to the app. Check the Supabase redirect URL com.cambuzz.app://auth-callback. ($detail)"
                            else ->
                                "Google sign-in could not be completed. Please try again or use email. ($detail)"
                        }
                    )
                }
                // Only the PKCE exchange is accepted. A token handed to this deep link
                // arrives without anything to validate it against, so any app on the phone
                // could install its own session here. The verifier this app generated for
                // the sign-in it started is the single thing that proves the callback is ours.
                val code = uri.getQueryParameter("code")
                val verifier = api.googleVerifier()
                if (!code.isNullOrEmpty() && !verifier.isNullOrEmpty()) {
                    withContext(Dispatchers.IO) { api.exchangePkce(code, verifier) }
                } else {
                    api.clearGoogleVerifier()
                    throw ApiException("Google sign-in could not be completed. Please try again or use email.")
                }
                api.clearGoogleVerifier()
                withContext(Dispatchers.IO) { runCatching { api.fetchUser() } }
                doConnect()
            }
        }
    }

    fun recoverPassword(email: String) {
        launchAction {
            if (!email.contains("@")) throw ApiException("Enter a valid email address.")
            withContext(Dispatchers.IO) { api.resetPassword(email.trim()) }
            feedback = "Check your email for the password reset link."
        }
    }

    fun logout() {
        viewModelScope.launch {
            launchAction {
                refreshJob?.cancel()
                withContext(Dispatchers.IO) { api.signOut() }
                state = null
                admission = null
                entries = emptyList()
                reactions = emptyList()
                pendingEmail = ""
                canManage = false
                stack = emptyList()
                route = Route.Tab("Hive")
                resetChat()
                realtime.stop()
                pendingSends.clear()
                realtimeConnected = false
                AlertService.stop(getApplication())
                NotifyCenter.reset(getApplication())
                pendingAlert = null
                phase = "welcome"
            }
        }
    }

    fun logoutNow() {
        refreshJob?.cancel()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { api.signOut() }
            state = null
            admission = null
            entries = emptyList()
            reactions = emptyList()
            pendingEmail = ""
            canManage = false
            stack = emptyList()
            route = Route.Tab("Hive")
            resetChat()
            realtime.stop()
            pendingSends.clear()
            realtimeConnected = false
            AlertService.stop(getApplication())
            NotifyCenter.reset(getApplication())
            pendingAlert = null
            busy = false
            phase = "welcome"
        }
    }

    // ---------- College request and enrollment ----------
    suspend fun requestCollege(fields: Map<String, String>) {
        perform {
            withContext(Dispatchers.IO) {
                try {
                    api.rpc("request_college", stringMapToJson(fields))
                } catch (e: ApiException) {
                    val msg = e.message ?: ""
                    throw ApiException(
                        if (msg == "Try again later" || msg.contains("Too many", true)) "Too many requests. Please try again later."
                        else "Check your college details and official website, then try again."
                    )
                }
            }
        }
    }

    suspend fun submitApplication(fields: Map<String, String>, imageUri: Uri?) {
        perform {
            if (imageUri == null) throw ApiException("Choose a student ID photo.")
            val year = fields["year"].orEmpty()
            val semester = fields["semester"].orEmpty()
            if (!Regex("[1-4]").matches(year) || !Regex("[1-8]").matches(semester) || (semester.toInt() + 1) / 2 != year.toInt()) {
                throw ApiException("Choose a matching year and semester.")
            }
            val ctx = getApplication<Application>()
            val upload = withContext(Dispatchers.IO) { ImageUtil.prepare(ctx, imageUri, maxSide = 1100, budget = 800_000) }
            withContext(Dispatchers.IO) {
                try {
                    api.apiMultipart("enroll", fields, mapOf("image" to upload))
                } catch (e: ApiException) {
                    val msg = e.message ?: ""
                    throw ApiException(
                        when {
                            e.status == 409 && msg.contains("Username", true) -> "Username unavailable. Choose a different username."
                            msg.contains("College unavailable", true) -> "This college is not accepting applications. Refresh the list and try again."
                            msg.contains("Invalid invitation", true) -> "This invite is invalid or expired. Remove it to continue."
                            else -> msg
                        }
                    )
                }
            }
            val current = admission
            admission = Admission(
                status = "pending",
                college = fields["college"],
                collegeName = current?.colleges?.firstOrNull { it.id == fields["college"] }?.name ?: current?.collegeName,
                colleges = current?.colleges ?: emptyList(),
            )
        }
    }

    fun checkApplication() {
        launchAction { doConnect() }
    }

    // ---------- Marks (like, save, going, join) ----------
    fun hasMark(postId: String, kind: String): Boolean =
        state?.marks?.any { it.uid == state?.me && it.post == postId && it.kind == kind } == true

    private fun anyMark(postId: String, uid: String, kind: String): Boolean =
        state?.marks?.any { it.uid == uid && it.post == postId && it.kind == kind } == true

    fun toggleMark(post: Post, kind: String) {
        launchAction {
            val has = hasMark(post.id, kind)
            val pending = kind == "join" && post.iv("access") == "Approval" && !has
            val active = !has && !(kind == "join" && hasMark(post.id, "pending"))
            val body = JSONObject().put("kind", kind).put("post", post.id).put("active", active).put("pending", pending)
            withContext(Dispatchers.IO) { api.apiPost("mark", body) }
            afterSave()
        }
    }

    fun joined(p: Post): Boolean = p.owner == state?.me || hasMark(p.id, "join")

    fun leads(p: Post): Boolean =
        p.owner == state?.me || state?.marks?.any { it.uid == state?.me && it.post == p.id && it.role == "leader" } == true

    fun clubMembers(p: Post): Int = 1 + (state?.marks?.count { it.post == p.id && it.kind == "join" } ?: 0)

    // ---------- Posts ----------
    fun publishPost(
        kind: String,
        fields: Map<String, String>,
        images: Map<String, Uri?>,
        editing: Post?,
        board: String,
        onDone: () -> Unit,
    ) {
        launchAction {
            val title = fields["title"]?.trim().orEmpty()
            val body = fields["body"]?.trim().orEmpty()
            val tag = fields["tag"]?.trim().orEmpty()
            if (title.isEmpty() || body.isEmpty() || tag.isEmpty()) throw ApiException("Complete the required fields.")
            val form = LinkedHashMap<String, String>()
            fields.forEach { (k, v) -> form[k] = v.trim() }
            form["title"] = title
            form["body"] = body
            form["tag"] = tag
            if (kind == "Events") {
                val start = parseIso(fields["start"])
                if (start <= System.currentTimeMillis()) throw ApiException("Choose a future date.")
                form["start"] = java.time.Instant.ofEpochMilli(start).toString()
                val end = fields["end"]?.trim().orEmpty()
                if (end.isNotEmpty()) {
                    val endMillis = parseIso(end)
                    if (endMillis <= start) throw ApiException("End must follow start.")
                    form["end"] = java.time.Instant.ofEpochMilli(endMillis).toString()
                }
                if (fields["status"] == "Cancelled") form["cancelledAt"] = isoNow()
            }
            if (kind == "Clubs") {
                val meeting = fields["meeting"]?.trim().orEmpty()
                if (meeting.isNotEmpty()) {
                    val m = parseIso(meeting)
                    if (m <= 0) throw ApiException("Check the next meeting date.")
                    form["meeting"] = java.time.Instant.ofEpochMilli(m).toString()
                }
            }
            form["kind"] = kind
            if (editing != null) form["edit"] = editing.id
            val ctx = getApplication<Application>()
            val present = images.filterValues { it != null }
            val count = present.size.coerceAtLeast(1)
            val budget = (4 * 1024 * 1024) / count
            val uploads = LinkedHashMap<String, UploadFile>()
            withContext(Dispatchers.IO) {
                present.forEach { (key, uri) ->
                    uploads[key] = ImageUtil.prepare(ctx, uri!!, maxSide = 1440, budget = budget)
                }
            }
            withContext(Dispatchers.IO) { api.apiMultipart("post", form, uploads) }
            afterSave()
            onDone()
        }
    }

    fun deletePost(p: Post, onDone: () -> Unit) {
        launchAction {
            withContext(Dispatchers.IO) { api.apiPost("delete", JSONObject().put("post", p.id)) }
            afterSave()
            onDone()
        }
    }

    // ---------- Messages ----------
    private fun chatRooms(s: AppState): List<String> {
        val ids = LinkedHashSet<String>()
        for (p in s.posts) if (p.kind == "Clubs" && (p.owner == s.me || hasMark(p.id, "join"))) ids.add(p.id)
        for (m in s.marks) if (m.uid == s.me && m.role == "leader") ids.add(m.post)
        return ids.toList()
    }

    private fun syncRealtime() {
        val s = state ?: return
        if (phase != "main" || !api.signedIn) return
        realtime.connect(s.me, chatRooms(s), realtimeCallbacks)
    }

    private fun withLocals(next: AppState, previous: AppState?): AppState {
        if (previous == null || previous.me != next.me) return next
        val locals = previous.messages.filter { it.local }
        if (locals.isEmpty()) return next
        val kept = locals.filter { l ->
            !next.messages.any { real ->
                !real.local && real.sender == next.me && real.body == l.body &&
                    real.recipient == l.recipient && real.club == l.club &&
                    (real.reply ?: "") == (l.reply ?: "") && real.time >= l.time - 15000
            }
        }
        (locals - kept.toSet()).forEach { pendingSends.remove(it.id) }
        if (kept.isEmpty()) return next
        return next.copy(messages = (next.messages + kept).sortedWith(compareBy({ it.time }, { it.id })))
    }

    private fun onRealtimeRow(eventType: String, row: JSONObject) {
        val current = state ?: return
        if (phase != "main") return
        val id = row.optString("id")
        if (id.isEmpty()) return
        if (eventType == "UPDATE") {
            val seen = !row.isNull("seen_at") && row.optString("seen_at").isNotEmpty()
            val body = row.str("body")
            var changed = false
            val messages = current.messages.map { m ->
                if (m.id == id && (m.seen != seen || (body != null && m.body != body))) {
                    changed = true
                    m.copy(seen = seen, body = body ?: m.body)
                } else m
            }
            if (changed) state = current.copy(messages = messages)
            return
        }
        if (eventType != "INSERT") return
        val sender = row.str("sender_id") ?: return
        val recipient = row.str("recipient_id")
        val club = row.str("club_id")
        val attachment = row.str("attachment")
        if (!attachment.isNullOrEmpty()) {
            // Photos need a signed URL; fetch only that conversation.
            pollThread(if (club == null) (if (sender == current.me) recipient else sender) else null, club)
            return
        }
        val fresh = Message(
            id = id,
            sender = sender,
            body = row.str("body") ?: "",
            time = parseIso(row.str("created_at") ?: ""),
            seen = !row.isNull("seen_at") && row.optString("seen_at").isNotEmpty(),
            recipient = recipient,
            club = club,
            announcement = row.str("announcement"),
            image = null,
            document = null,
            audio = null,
            reply = row.str("reply"),
        )
        mergeRealtime(fresh)
    }

    private fun mergeRealtime(fresh: Message) {
        val current = state ?: return
        val existing = current.messages.firstOrNull { it.id == fresh.id }
        if (existing != null) {
            if (existing.seen != fresh.seen || existing.body != fresh.body) {
                state = current.copy(messages = current.messages.map {
                    if (it.id == fresh.id) it.copy(seen = fresh.seen, body = fresh.body) else it
                })
            }
            return
        }
        val me = current.me
        var matched: PendingMobileSend? = null
        var matchedLocalId: String? = null
        if (fresh.sender == me) {
            for (job in pendingSends.values) {
                val local = current.messages.firstOrNull { it.id == job.id }
                if (local != null && local.pending &&
                    job.body == fresh.body && job.peer == fresh.recipient &&
                    job.room == fresh.club && (job.reply ?: "") == (fresh.reply ?: "")
                ) {
                    matched = job
                    matchedLocalId = local.id
                    break
                }
            }
        }
        val messages: List<Message> = if (matched != null && matchedLocalId != null) {
            pendingSends.remove(matched.id)
            current.messages.map {
                if (it.id == matchedLocalId) fresh.copy(local = false, pending = false, failed = false) else it
            }
        } else current.messages + fresh
        val sorted = messages.sortedWith(compareBy({ it.time }, { it.id }))
        state = current.copy(messages = sorted)
        val open = route as? Route.Chat
        if (open != null && open.peer != null && fresh.club == null && fresh.sender == open.peer && fresh.recipient == me && !fresh.seen) {
            markRead(fresh.sender)
        }
        notifyFromState(state ?: current)
    }

    private fun setLocalState(id: String, pending: Boolean, failed: Boolean) {
        val current = state ?: return
        state = current.copy(messages = current.messages.map {
            if (it.id == id) it.copy(pending = pending, failed = failed) else it
        })
    }

    private fun replaceLocal(id: String, confirmed: Message) {
        val current = state ?: return
        var found = false
        val messages = current.messages.map { m ->
            if (m.id == id) {
                found = true
                confirmed.copy(local = false, pending = false, failed = false)
            } else m
        }.sortedWith(compareBy({ it.time }, { it.id }))
        if (found) state = current.copy(messages = messages)
    }

    private fun deliverMessage(job: PendingMobileSend) {
        viewModelScope.launch {
            val owner = state?.me ?: return@launch
            val ctx = getApplication<Application>()
            setLocalState(job.id, pending = true, failed = false)
            try {
                val fields = LinkedHashMap<String, String>()
                fields["body"] = job.body
                if (job.peer != null) fields["peer"] = job.peer
                if (job.room != null) fields["post"] = job.room
                if (!job.reply.isNullOrEmpty()) fields["reply"] = job.reply
                val result = withContext(Dispatchers.IO) {
                    when {
                        job.voice != null -> {
                            val bytes = job.voice.readBytes()
                            if (bytes.isEmpty()) throw ApiException("Could not record the voice message.")
                            api.apiMultipart("message", fields, mapOf("audio" to UploadFile(bytes, "audio/mp4", "voice.m4a")))
                        }
                        job.attachmentUri != null -> {
                            val type = ctx.contentResolver.getType(job.attachmentUri)
                            val attach = if (type == "application/pdf") ImageUtil.preparePdf(ctx, job.attachmentUri)
                            else ImageUtil.prepare(ctx, job.attachmentUri, maxSide = 1280, budget = 1_200_000)
                            api.apiMultipart("message", fields, mapOf("image" to attach))
                        }
                        else -> api.apiMultipart("message", fields)
                    }
                }
                val record = result.obj("record")?.let { parseMessage(it) }
                if (state?.me != owner) return@launch
                if (record != null) replaceLocal(job.id, record) else pollThread(job.peer, job.room)
                pendingSends.remove(job.id)
                job.voice?.let { runCatching { it.delete() } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (state?.me == owner) {
                    setLocalState(job.id, pending = false, failed = true)
                    notice = (e.message ?: "Message not sent.") + " Tap Retry."
                }
            }
        }
    }

    fun retryMessage(id: String) {
        val job = pendingSends[id] ?: return
        deliverMessage(job)
    }

    fun sendMessage(
        body: String,
        peer: String?,
        room: String?,
        reply: String?,
        attachmentUri: Uri?,
        onDone: () -> Unit,
    ) {
        val current = state ?: return
        val ctx = getApplication<Application>()
        val trimmed = body.trim()
        if (trimmed.isEmpty() && attachmentUri == null) return
        val mime = if (attachmentUri != null) ctx.contentResolver.getType(attachmentUri) else null
        val text = trimmed.ifEmpty { if (mime == "application/pdf") "Document" else "Photo" }
        if (text.length > 1400) {
            notice = "Please shorten your message."
            return
        }
        val id = "local-" + UUID.randomUUID()
        val preview = if (attachmentUri != null && mime != "application/pdf") attachmentUri.toString() else null
        val local = Message(
            id = id,
            sender = current.me,
            body = text,
            time = System.currentTimeMillis(),
            seen = false,
            recipient = peer,
            club = room,
            announcement = null,
            image = preview,
            document = null,
            audio = null,
            reply = reply,
            local = true,
            pending = true,
        )
        state = current.copy(messages = (current.messages + local).sortedWith(compareBy({ it.time }, { it.id })))
        val job = PendingMobileSend(id, text, peer, room, reply, attachmentUri = attachmentUri)
        pendingSends[id] = job
        onDone()
        deliverMessage(job)
    }

    fun sendVoice(file: File, peer: String?, room: String?, reply: String?, onDone: () -> Unit) {
        val current = state ?: return
        if (file.length() == 0L) {
            notice = "Could not record the voice message."
            return
        }
        if (file.length() > 3_145_728L) {
            file.delete()
            notice = "Voice message is too long."
            return
        }
        val id = "local-" + UUID.randomUUID()
        val local = Message(
            id = id,
            sender = current.me,
            body = "Voice message",
            time = System.currentTimeMillis(),
            seen = false,
            recipient = peer,
            club = room,
            announcement = null,
            image = null,
            document = null,
            audio = null,
            reply = reply,
            local = true,
            pending = true,
        )
        state = current.copy(messages = (current.messages + local).sortedWith(compareBy({ it.time }, { it.id })))
        val job = PendingMobileSend(id, "Voice message", peer, room, reply, voice = file)
        pendingSends[id] = job
        onDone()
        deliverMessage(job)
    }

    fun downloadAudio(path: String, onDone: (Result<File>) -> Unit) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val res = runCatching {
                withContext(Dispatchers.IO) {
                    val dir = File(ctx.cacheDir, "voice")
                    dir.mkdirs()
                    val file = File(dir, path.substringAfterLast("/").ifEmpty { "voice.m4a" })
                    if (!file.exists() || file.length() == 0L) file.writeBytes(api.downloadAudio(path))
                    file
                }
            }
            onDone(res)
        }
    }

    private fun inThread(m: Message, peer: String?, room: String?): Boolean =
        if (room != null) m.club == room
        else if (peer != null) m.club == null && (m.sender == peer || m.recipient == peer)
        else false

    /**
     * Loads only the latest messages of the open chat. The small read keeps messages,
     * the seen ticks and new incoming messages fresh without a full campus reload.
     */
    suspend fun syncThread(peer: String?, room: String?) {
        if (peer == null && room == null) return
        if (threadSyncing) return
        val current = state ?: return
        threadSyncing = true
        try {
            val fresh = withContext(Dispatchers.IO) { api.loadThread(peer, room) }
            val live = state ?: return
            if (live.me != current.me) return
            val fetched = fresh.map { it.id }.toSet()
            val oldest = fresh.minOfOrNull { it.time } ?: Long.MAX_VALUE
            val threadRows = live.messages.filter { m -> inThread(m, peer, room) }
            val localsRaw = threadRows.filter { it.local }
            val keptLocals = localsRaw.filter { l ->
                !fresh.any { real ->
                    real.sender == live.me && real.body == l.body && real.recipient == l.recipient &&
                        real.club == l.club && (real.reply ?: "") == (l.reply ?: "") && real.time >= l.time - 15000
                }
            }
            (localsRaw - keptLocals.toSet()).forEach { pendingSends.remove(it.id) }
            val others = live.messages.filter { m -> !inThread(m, peer, room) }
            val older = threadRows.filter { m -> !m.local && m.id !in fetched && m.time <= oldest }
            val merged = (others + older + keptLocals + fresh).sortedWith(compareBy({ it.time }, { it.id }))
            val unread = peer != null && merged.any { it.sender == peer && it.recipient == live.me && !it.seen }
            val shown = if (unread) {
                merged.map { if (it.sender == peer && it.recipient == live.me) it.copy(seen = true) else it }
            } else merged
            state = live.copy(messages = shown)
            notifyFromState(state ?: live)
            // A message that arrives in the open private chat is read at once.
            if (unread) {
                runCatching { withContext(Dispatchers.IO) { api.apiPost("read", JSONObject().put("peer", peer)) } }
            }
        } finally {
            threadSyncing = false
        }
    }

    /** Quiet background thread sync. Errors are ignored; the next tick tries again. */
    fun pollThread(peer: String?, room: String?) {
        if (peer == null && room == null) return
        viewModelScope.launch {
            try {
                syncThread(peer, room)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun markRead(peer: String) {
        viewModelScope.launch {
            try {
                val current = state ?: return@launch
                val hasUnread = current.messages.any { it.sender == peer && it.recipient == current.me && !it.seen }
                if (!hasUnread) return@launch
                state = current.copy(messages = current.messages.map {
                    if (it.sender == peer && it.recipient == current.me) it.copy(seen = true) else it
                })
                withContext(Dispatchers.IO) { api.apiPost("read", JSONObject().put("peer", peer)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun markAllSeen() {
        launchAction {
            withContext(Dispatchers.IO) { api.apiPost("seen", JSONObject()) }
            afterSave()
        }
    }

    fun deleteMessage(id: String) {
        launchAction {
            withContext(Dispatchers.IO) { api.rest("messages", "DELETE", "id=eq.$id") }
            afterSave()
        }
    }

    fun react(messageId: String, emoji: String) {
        launchAction {
            val me = state?.me ?: return@launchAction
            val mine = reactions.firstOrNull { it.message == messageId && it.student == me }
            val remove = mine != null && mine.emoji == emoji
            withContext(Dispatchers.IO) {
                when {
                    remove -> api.rest("chat_reactions", "DELETE", "message=eq.$messageId&student=eq.$me")
                    mine != null -> api.rest("chat_reactions", "PATCH", "message=eq.$messageId&student=eq.$me", JSONObject().put("emoji", emoji).toString())
                    else -> api.rest("chat_reactions", "POST", "", JSONObject().put("message", messageId).put("emoji", emoji).put("student", me).toString(), prefer = "return=minimal")
                }
            }
            reactions = reactions.filter { it.message != messageId || it.student != me } +
                if (remove) emptyList() else listOf(Reaction(messageId, me, emoji))
        }
    }

    fun loadReactions(ids: List<String>) {
        if (ids.isEmpty()) {
            reactions = emptyList()
            return
        }
        viewModelScope.launch {
            try {
                val rows = withContext(Dispatchers.IO) {
                    api.rest("chat_reactions", "GET", "select=student,emoji,message&message=in.(${ids.takeLast(100).joinToString(",")})")
                }
                val arr = JSONArray(rows)
                val list = mutableListOf<Reaction>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    list.add(Reaction(o.optString("message"), o.optString("student"), o.optString("emoji")))
                }
                reactions = list
            } catch (_: Exception) {
                reactions = emptyList()
            }
        }
    }

    fun loadEarlier() {
        launchAction {
            val thread = activeThread ?: return@launchAction
            val nextDepth = 1000000
            val previous = historyDepth
            historyDepth = nextDepth
            try {
                val s = withContext(Dispatchers.IO) { api.loadAllState(thread, nextDepth) }
                if (!s.enroll) {
                    state = withLocals(s, state)
                    syncRealtime()
                }
            } catch (e: Exception) {
                historyDepth = previous
                throw e
            }
        }
    }

    // ---------- Rooms (private groups) ----------
    fun roomOp(op: String, room: String? = null, student: String? = null, title: String = "", onCreated: ((String) -> Unit)? = null) {
        launchAction {
            val params = JSONObject().put("op", op).put("room", room ?: JSONObject.NULL).put("student", student ?: JSONObject.NULL).put("title", title.trim())
            val res = withContext(Dispatchers.IO) { api.rpc("room_op", params) }
            afterSave()
            if (op == "Create") {
                val id = res.trim().trim('"')
                if (id.isNotEmpty()) onCreated?.invoke(id)
            }
        }
    }

    fun manageMember(postId: String, uid: String, role: String?) {
        launchAction {
            withContext(Dispatchers.IO) {
                if (role != null) api.rest("club_members", "PATCH", "club_id=eq.$postId&profile_id=eq.$uid", JSONObject().put("role", role).toString())
                else api.rest("club_members", "DELETE", "club_id=eq.$postId&profile_id=eq.$uid")
            }
            afterSave()
        }
    }

    fun announce(clubId: String, headline: String, body: String, onDone: () -> Unit) {
        launchAction {
            val h = headline.trim()
            val b = body.trim()
            if (h.isEmpty() || b.isEmpty()) throw ApiException("Enter a headline and a message.")
            val fields = LinkedHashMap<String, String>()
            fields["post"] = clubId
            fields["announcement"] = h
            fields["body"] = b
            withContext(Dispatchers.IO) { api.apiMultipart("message", fields) }
            runCatching { syncThread(null, clubId) }
            onDone()
        }
    }

    // ---------- Marketplace and community actions ----------
    fun requestListing(p: Post, note: String) {
        launchAction {
            val current = state ?: return@launchAction
            if (p.owner == current.me) return@launchAction
            if (current.requests.any { it.postId == p.id && it.requesterId == current.me && it.status != "cancelled" }) return@launchAction
            if (note.length > 500) throw ApiException("Please shorten your note.")
            if ((p.iv("status") ?: "Available") != "Available") throw ApiException("Listing unavailable")
            withContext(Dispatchers.IO) {
                api.rpc("trade", JSONObject().put("listing", p.id).put("decision", "pending").put("note_text", note.trim()))
            }
            afterSave()
        }
    }

    fun decideRequest(postId: String, requestId: String, status: String) {
        launchAction {
            withContext(Dispatchers.IO) {
                api.rpc("trade", JSONObject().put("listing", postId).put("decision", status).put("request_id", requestId))
            }
            afterSave()
        }
    }

    fun community(op: String, subject: String, target: String? = null, score: Int? = null) {
        launchAction {
            val params = JSONObject().put("op", op).put("subject", subject).put("target", target ?: JSONObject.NULL).put("score", score ?: JSONObject.NULL)
            withContext(Dispatchers.IO) { api.rpc("community_action", params) }
            afterSave()
        }
    }

    fun ownActivity(kind: String, target: String? = null, post: String? = null): Activity? {
        val current = state ?: return null
        return current.activity.firstOrNull { it.kind == kind && it.actor == current.me && it.target == target && it.post == post }
    }

    fun act(kind: String, target: String? = null, post: String? = null, body: String = "") {
        launchAction {
            val me = state?.me ?: return@launchAction
            val old = if (kind == "report" || kind == "comment") null else ownActivity(kind, target, post)
            withContext(Dispatchers.IO) {
                if (old != null) {
                    api.rest("activity", "DELETE", "id=eq.${old.id}")
                } else {
                    val row = JSONObject().put("kind", kind).put("target", target ?: JSONObject.NULL).put("post", post ?: JSONObject.NULL).put("body", body)
                    api.rest("activity", "POST", "", row.toString(), prefer = "return=minimal")
                }
            }
            if (kind == "report") notice = "Report submitted for review."
            afterSave()
            if (me.isEmpty()) Unit
        }
    }

    // ---------- Polls ----------
    fun loadPoll(postId: String) {
        viewModelScope.launch {
            try {
                val rows = withContext(Dispatchers.IO) { api.rest("poll_choices", "GET", "select=student,choice&post=eq.$postId") }
                val arr = JSONArray(rows)
                val list = mutableListOf<PollVote>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    list.add(PollVote(o.optString("student"), o.optString("choice")))
                }
                pollVotes = pollVotes + (postId to list)
            } catch (_: Exception) {
            }
        }
    }

    fun votePoll(postId: String, choice: String?) {
        launchAction {
            val me = state?.me ?: return@launchAction
            val votes = pollVotes[postId] ?: emptyList()
            val own = votes.firstOrNull { it.student == me }
            if (choice != null) {
                withContext(Dispatchers.IO) {
                    if (own != null) api.rest("poll_choices", "DELETE", "post=eq.$postId&student=eq.$me")
                    else api.rest("poll_choices", "POST", "", JSONObject().put("post", postId).put("choice", choice).toString(), prefer = "return=minimal")
                }
            }
            val rows = withContext(Dispatchers.IO) { api.rest("poll_choices", "GET", "select=student,choice&post=eq.$postId") }
            val arr = JSONArray(rows)
            val list = mutableListOf<PollVote>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(PollVote(o.optString("student"), o.optString("choice")))
            }
            pollVotes = pollVotes + (postId to list)
        }
    }

    // ---------- Profile ----------
    fun saveProfile(fields: Map<String, String>, username: String?, imageUri: Uri?, onDone: () -> Unit) {
        launchAction {
            val me = state?.me ?: return@launchAction
            val name = fields["name"]?.trim().orEmpty()
            if (name.isEmpty()) throw ApiException("Enter a name.")
            val form = LinkedHashMap<String, String>()
            fields.forEach { (k, v) -> form[k] = v }
            if (!username.isNullOrBlank()) {
                val u = username.trim().lowercase()
                if (!Regex("[a-z][a-z0-9_]{2,23}").matches(u)) throw ApiException("Start with a letter. Use 3–24 letters, digits or underscores.")
                try {
                    withContext(Dispatchers.IO) { api.rpc("student_review", JSONObject().put("op", "claim").put("payload", JSONObject().put("username", u))) }
                } catch (_: ApiException) {
                    throw ApiException("Username unavailable. Try another.")
                }
            }
            val ctx = getApplication<Application>()
            val uploads = if (imageUri != null) {
                mapOf("image" to withContext(Dispatchers.IO) { ImageUtil.prepare(ctx, imageUri, maxSide = 1440, budget = 3_500_000) })
            } else emptyMap()
            withContext(Dispatchers.IO) { api.apiMultipart("profile", form, uploads) }
            if (me.isEmpty()) Unit
            afterSave()
            onDone()
        }
    }

    fun changePassword(password: String, onDone: () -> Unit) {
        launchAction {
            if (password.length < 12) throw ApiException("Choose a password with at least 12 characters.")
            withContext(Dispatchers.IO) { api.updatePassword(password) }
            onDone()
        }
    }

    fun signOutOtherDevices() {
        launchAction {
            withContext(Dispatchers.IO) { api.signOutOthers() }
            feedback = "Other sessions signed out. Existing tokens expire automatically."
        }
    }

    fun deleteAccount(onDone: () -> Unit) {
        launchAction {
            withContext(Dispatchers.IO) { api.rpc("close_account", JSONObject().put("confirmation", "DELETE")) }
            withContext(Dispatchers.IO) { api.signOut() }
            state = null
            entries = emptyList()
            stack = emptyList()
            route = Route.Tab("Hive")
            resetChat()
            realtime.stop()
            pendingSends.clear()
            realtimeConnected = false
            AlertService.stop(getApplication())
            NotifyCenter.reset(getApplication())
            pendingAlert = null
            phase = "welcome"
            onDone()
        }
    }

    // ---------- Study entries (Campus desk) ----------
    fun loadEntries() {
        val me = state?.me ?: return
        entriesJob?.cancel()
        entriesJob = viewModelScope.launch {
            try {
                val rows = withContext(Dispatchers.IO) { api.rest("study_entries", "GET", "select=id,section,label,data&student=eq.$me") }
                val arr = JSONArray(rows)
                val list = mutableListOf<Entry>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    list.add(Entry(o.optString("id"), o.optString("label"), o.optString("section"), o.obj("data")?.stringMap() ?: emptyMap()))
                }
                entries = list
                entriesProblem = null
            } catch (_: Exception) {
                entriesProblem = "Could not load your private entries."
            }
        }
    }

    fun saveEntry(row: Entry, del: Boolean = false, onDone: (Boolean) -> Unit = {}) {
        launchAction {
            val me = state?.me ?: return@launchAction
            withContext(Dispatchers.IO) {
                if (del) {
                    api.rest("study_entries", "DELETE", "id=eq.${row.id}&student=eq.$me")
                } else {
                    val o = JSONObject()
                        .put("id", row.id)
                        .put("student", me)
                        .put("section", row.section)
                        .put("label", row.label)
                        .put("data", stringMapToJson(row.data))
                    api.rest("study_entries", "POST", "", o.toString(), prefer = "resolution=merge-duplicates,return=minimal")
                }
            }
            entries = entries.filter { it.id != row.id } + if (del) emptyList() else listOf(row)
            onDone(true)
        }
    }

    // ---------- Document download ----------
    fun downloadDocument(path: String, onDone: (Result<File>) -> Unit) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val res = runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = api.downloadDocument(path)
                    val dir = File(ctx.cacheDir, "docs")
                    dir.mkdirs()
                    val file = File(dir, "CamBuzz-document.pdf")
                    file.writeBytes(bytes)
                    file
                }
            }
            onDone(res)
        }
    }

    // ---------- Device preferences ----------
    fun toggleArchive(id: String) {
        archived = if (id in archived) archived - id else archived + id
        prefs.edit().putStringSet("archived", archived).apply()
    }

    fun changeTheme(t: String) {
        theme = t
        prefs.edit().putString("appearance", t).apply()
    }

    fun changeLead(minutes: Int) {
        lead = minutes
        prefs.edit().putInt("lead", minutes).apply()
    }

    /** Flips one of the web-style device switches in Settings. */
    fun togglePref(key: String) {
        val next = when (key) {
            "sendEnter" -> !sendEnter
            "previews" -> !previews
            "badges" -> !badges
            "compact" -> !compactInbox
            "campusAlerts" -> !campusAlerts
            "clubAlerts" -> !clubAlerts
            "marketAlerts" -> !marketAlerts
            else -> return
        }
        when (key) {
            "sendEnter" -> sendEnter = next
            "previews" -> previews = next
            "badges" -> badges = next
            "compact" -> compactInbox = next
            "campusAlerts" -> campusAlerts = next
            "clubAlerts" -> clubAlerts = next
            "marketAlerts" -> marketAlerts = next
        }
        prefs.edit().putBoolean(key, next).apply()
    }

    fun changeMarketMode(mode: String) {
        marketMode = mode
        prefs.edit().putString("marketMode", mode).apply()
    }

    fun togglePin(id: String) {
        pins = if (id in pins) pins - id else setOf(id) + pins
        prefs.edit().putStringSet("pins", pins).apply()
    }

    fun markAlertRead(key: String) {
        readAlerts = (setOf(key) + readAlerts).take(300).toSet()
        prefs.edit().putStringSet("readAlerts", readAlerts).apply()
    }
}
