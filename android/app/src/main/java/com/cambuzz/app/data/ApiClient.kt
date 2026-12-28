package com.cambuzz.app.data

import android.content.Context
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import com.cambuzz.app.data.bool
import com.cambuzz.app.data.obj
import com.cambuzz.app.data.str
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ApiException(message: String, val status: Int = 0) : Exception(message)

data class UploadFile(val bytes: ByteArray, val mime: String, val name: String)

class ApiClient(context: Context) {
    companion object {
        // One lock for the whole process, so the app and the alert service never
        // refresh the same sign-in token at the same time.
        private val sessionLock = Any()
        // Same hosted backends that the web version uses.
        const val SUPABASE_URL = "https://fflzxjtlrknrpyxndvfk.supabase.co"
        const val SUPABASE_KEY = "sb_publishable_2xClmLuSsQXLnMAqLeeZSw_ywQcb-5i"
        const val API_BASE = "https://sturent-beta.vercel.app"
        const val AUTH_REDIRECT = "com.cambuzz.app://auth-callback"
    }

    private val appContext = context.applicationContext
    private val store = SessionStore(appContext)
    private val stateCache = File(appContext.cacheDir, "campus_state.json")
    private val stateCacheUser = File(appContext.cacheDir, "campus_state_user")
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    var accessToken: String? = store.secret("access_token")
        private set
    var refreshToken: String? = store.secret("refresh_token")
        private set
    var userId: String? = store.plainString("user_id", null)
        private set
    var email: String? = store.plainString("email", null)
        private set
    private var expiresAt: Long = store.plainLong("expires_at", 0L)
    val signedIn: Boolean get() = accessToken != null

    private fun saveSession(o: JSONObject) {
        val at = o.str("access_token") ?: return
        accessToken = at
        refreshToken = o.str("refresh_token") ?: refreshToken
        userId = o.obj("user")?.str("id") ?: userId
        email = o.obj("user")?.str("email") ?: email
        val expiresIn = o.lng("expires_in").takeIf { it > 0 } ?: 3600L
        expiresAt = System.currentTimeMillis() + expiresIn * 1000L
        store.putSecret("access_token", accessToken)
        store.putSecret("refresh_token", refreshToken)
        store.putPlain("user_id", userId)
        store.putPlain("email", email)
        store.putPlainLong("expires_at", expiresAt)
    }

    private fun clearSession() {
        accessToken = null
        refreshToken = null
        userId = null
        email = null
        expiresAt = 0L
        store.wipe()
        clearCachedState()
    }

    // ---------- Saved campus data (shown at once on the next launch) ----------
    private fun saveCachedState(raw: String) {
        try {
            stateCache.writeText(raw)
            stateCacheUser.writeText(userId ?: "")
        } catch (_: Exception) {
        }
    }

    fun loadCachedState(): AppState? {
        try {
            if (!stateCache.exists()) return null
            val owner = if (stateCacheUser.exists()) stateCacheUser.readText() else ""
            if (owner.isNotEmpty() && owner != (userId ?: "")) return null
            val state = parseState(JSONObject(stateCache.readText()))
            if (state.enroll || state.me.isEmpty()) return null
            return state
        } catch (_: Exception) {
            return null
        }
    }

    private fun clearCachedState() {
        try {
            stateCache.delete()
            stateCacheUser.delete()
        } catch (_: Exception) {
        }
    }

    private fun errorText(status: Int, body: String): String {
        val text = try {
            val o = JSONObject(body)
            o.str("error_description") ?: o.str("msg") ?: o.str("message") ?: o.str("error") ?: ""
        } catch (_: Exception) {
            ""
        }
        if (text.isEmpty()) return "The campus service did not respond. Please check your connection. ($status)"
        return when {
            text.contains("over_email_send_rate_limit") || status == 429 -> "Too many requests. Please wait before trying again."
            text.contains("invalid_credentials", true) || text.contains("Invalid login credentials", true) || text.contains("Invalid credentials", true) -> "Email or password is incorrect."
            text.contains("Email not confirmed", true) -> "Verify your email with the code we sent you."
            text.contains("otp_expired", true) -> "Invalid or expired code. Enter the latest code or request another."
            text.contains("User not found", true) -> "Could not send a code. Check your email address or create an account."
            text.contains("already registered", true) || text.contains("already been registered", true) -> "This email already has an account. Sign in instead."
            text.contains("Password should be", true) -> "Choose a password with at least 12 characters."
            text.contains("pkce", true) || text.contains("invalid_grant", true) || text.contains("code challenge", true) -> "Google sign-in expired or was interrupted. Please try again."
            text.contains("provider is not enabled", true) || text.contains("unsupported provider", true) -> "Google sign-in is not enabled for this project. Use email instead."
            status == 413 -> "Choose an image smaller than 8 MB."
            else -> text
        }
    }

    private fun exec(req: Request): String {
        try {
            http.newCall(req).execute().use { res ->
                val body = res.body?.string() ?: ""
                if (!res.isSuccessful) throw ApiException(errorText(res.code, body), res.code)
                return body
            }
        } catch (e: ApiException) {
            throw e
        } catch (_: IOException) {
            throw ApiException("Could not reach CamBuzz. Check your connection and try again.")
        }
    }

    private fun jsonBody(o: JSONObject) = o.toString().toRequestBody(jsonMedia)

    // ---------- Supabase Auth ----------

    fun signInPassword(email: String, password: String) {
        val req = Request.Builder()
            .url("$SUPABASE_URL/auth/v1/token?grant_type=password")
            .header("apikey", SUPABASE_KEY)
            .post(jsonBody(JSONObject().put("email", email).put("password", password)))
            .build()
        saveSession(JSONObject(exec(req)))
    }

    /** Returns true when a session is created right away, false when an email code is required. */
    fun signUp(email: String, password: String): Boolean {
        val req = Request.Builder()
            .url("$SUPABASE_URL/auth/v1/signup")
            .header("apikey", SUPABASE_KEY)
            .post(jsonBody(JSONObject().put("email", email).put("password", password)))
            .build()
        val res = JSONObject(exec(req))
        if (res.str("access_token") != null) {
            saveSession(res)
            return true
        }
        return false
    }

    fun sendOtp(email: String) {
        val req = Request.Builder()
            .url("$SUPABASE_URL/auth/v1/otp")
            .header("apikey", SUPABASE_KEY)
            .post(jsonBody(JSONObject().put("email", email).put("create_user", false)))
            .build()
        exec(req)
    }

    fun resendSignup(email: String) {
        val req = Request.Builder()
            .url("$SUPABASE_URL/auth/v1/resend")
            .header("apikey", SUPABASE_KEY)
            .post(jsonBody(JSONObject().put("type", "signup").put("email", email)))
            .build()
        exec(req)
    }

    fun googleProviderEnabled(): Boolean {
        val req = Request.Builder()
            .url("$SUPABASE_URL/auth/v1/settings")
            .header("apikey", SUPABASE_KEY)
            .get()
            .build()
        val res = JSONObject(exec(req))
        return res.obj("external")?.bool("google") == true
    }

    // The PKCE verifier must survive Android closing the app while the browser is open. It is
    // stored encrypted because it is the single value that authorises the sign-in callback.
    fun saveGoogleVerifier(v: String) {
        store.putSecret("google_verifier", v)
    }

    fun googleVerifier(): String? = store.secret("google_verifier")

    fun clearGoogleVerifier() {
        store.putSecret("google_verifier", null)
    }

    fun exchangePkce(code: String, verifier: String) {
        val req = Request.Builder()
            .url("$SUPABASE_URL/auth/v1/token?grant_type=pkce")
            .header("apikey", SUPABASE_KEY)
            .post(jsonBody(JSONObject().put("auth_code", code).put("code_verifier", verifier)))
            .build()
        saveSession(JSONObject(exec(req)))
    }

    fun fetchUser() {
        refreshIfNeeded()
        val req = Request.Builder()
            .url("$SUPABASE_URL/auth/v1/user")
            .header("apikey", SUPABASE_KEY)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        val res = JSONObject(exec(req))
        userId = res.str("id") ?: userId
        email = res.str("email") ?: email
        store.putPlain("user_id", userId)
        store.putPlain("email", email)
    }

    fun verifyOtp(email: String, token: String) {
        val req = Request.Builder()
            .url("$SUPABASE_URL/auth/v1/verify")
            .header("apikey", SUPABASE_KEY)
            .post(jsonBody(JSONObject().put("type", "email").put("email", email).put("token", token)))
            .build()
        val res = JSONObject(exec(req))
        if (res.str("access_token") == null) throw ApiException("Invalid or expired code. Enter the latest code or request another.")
        saveSession(res)
    }

    fun refreshIfNeeded() {
        synchronized(sessionLock) {
            // The store is the shared copy. Use a token another client already refreshed.
            if (store.plainString("user_id", null) == null) {
                accessToken = null
                refreshToken = null
                expiresAt = 0L
                throw ApiException("Sign in again to continue.", 401)
            }
            store.secret("access_token")?.let { accessToken = it }
            store.secret("refresh_token")?.let { refreshToken = it }
            val savedExpiry = store.plainLong("expires_at", 0L)
            if (savedExpiry > expiresAt) expiresAt = savedExpiry
            if (accessToken == null) throw ApiException("Sign in again to continue.", 401)
            if (System.currentTimeMillis() < expiresAt - 60000L) return
            val rt = refreshToken ?: throw ApiException("Sign in again to continue.", 401)
            val req = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/token?grant_type=refresh_token")
                .header("apikey", SUPABASE_KEY)
                .post(jsonBody(JSONObject().put("refresh_token", rt)))
                .build()
            try {
                saveSession(JSONObject(exec(req)))
            } catch (_: Exception) {
                clearSession()
                throw ApiException("Sign in again to continue.", 401)
            }
        }
    }

    fun signOut() {
        val at = accessToken
        if (at != null) {
            try {
                val req = Request.Builder()
                    .url("$SUPABASE_URL/auth/v1/logout")
                    .header("apikey", SUPABASE_KEY)
                    .header("Authorization", "Bearer $at")
                    .post(ByteArray(0).toRequestBody(null))
                    .build()
                exec(req)
            } catch (_: Exception) {
                // Always allow sign out, even when the provider is unreachable.
            }
        }
        clearSession()
    }

    fun signOutOthers() {
        refreshIfNeeded()
        val req = Request.Builder()
            .url("$SUPABASE_URL/auth/v1/logout?scope=others")
            .header("apikey", SUPABASE_KEY)
            .header("Authorization", "Bearer $accessToken")
            .post(ByteArray(0).toRequestBody(null))
            .build()
        exec(req)
    }

    fun updatePassword(password: String) {
        refreshIfNeeded()
        val req = Request.Builder()
            .url("$SUPABASE_URL/auth/v1/user")
            .header("apikey", SUPABASE_KEY)
            .header("Authorization", "Bearer $accessToken")
            .put(jsonBody(JSONObject().put("password", password)))
            .build()
        exec(req)
    }

    fun resetPassword(email: String) {
        val req = Request.Builder()
            .url("$SUPABASE_URL/auth/v1/recover")
            .header("apikey", SUPABASE_KEY)
            .post(jsonBody(JSONObject().put("email", email)))
            .build()
        exec(req)
    }

    // ---------- Supabase data (RPC and tables) ----------

    fun rpc(name: String, params: JSONObject = JSONObject()): String {
        refreshIfNeeded()
        val req = Request.Builder()
            .url("$SUPABASE_URL/rest/v1/rpc/$name")
            .header("apikey", SUPABASE_KEY)
            .header("Authorization", "Bearer $accessToken")
            .post(jsonBody(params))
            .build()
        return exec(req)
    }

    fun rest(table: String, method: String = "GET", query: String = "", body: String? = null, prefer: String? = null): String {
        refreshIfNeeded()
        val url = "$SUPABASE_URL/rest/v1/$table" + if (query.isNotEmpty()) "?$query" else ""
        val b = Request.Builder()
            .url(url)
            .header("apikey", SUPABASE_KEY)
            .header("Authorization", "Bearer $accessToken")
        if (prefer != null) b.header("Prefer", prefer)
        when (method.uppercase()) {
            "POST" -> b.post((body ?: "{}").toRequestBody(jsonMedia))
            "PATCH" -> b.patch((body ?: "{}").toRequestBody(jsonMedia))
            "DELETE" -> b.delete()
            else -> b.get()
        }
        return exec(b.build())
    }

    // ---------- CamBuzz campus API ----------

    fun loadState(offset: Int = 0, parts: List<String>? = null, thread: String? = null, depth: Int? = null): AppState {
        refreshIfNeeded()
        val q = StringBuilder("?offset=$offset")
        if (!parts.isNullOrEmpty()) q.append("&parts=").append(parts.joinToString(","))
        if (!thread.isNullOrEmpty()) {
            q.append("&thread=").append(URLEncoder.encode(thread, "UTF-8"))
            q.append("&depth=").append(depth ?: 1000000)
        }
        val req = Request.Builder()
            .url("$API_BASE/api/state$q")
            .header("Authorization", "Bearer $accessToken")
            .header("apikey", SUPABASE_KEY)
            .get()
            .build()
        val text = exec(req)
        if (offset == 0 && thread.isNullOrEmpty()) saveCachedState(text)
        return parseState(JSONObject(text))
    }

    fun loadAllState(thread: String? = null, depth: Int? = null): AppState {
        val first = loadState(thread = thread, depth = depth)
        if (first.enroll) return first
        val pages = mutableListOf(first)
        var batch = first
        var offset = 200
        while (batch.more && offset < 40000) {
            val next = loadState(offset = offset, parts = batch.pending, thread = thread, depth = depth)
            if (next.enroll || next.me != first.me) throw ApiException("Your campus access changed. Please reload.")
            pages.add(next)
            batch = next
            offset += 200
        }
        return mergePages(pages)
    }

    /** Loads only the latest messages of one chat thread. Small request for live chat updates. */
    fun loadThread(peer: String? = null, room: String? = null): List<Message> {
        refreshIfNeeded()
        val q = if (room != null) "?room=" + URLEncoder.encode(room, "UTF-8")
                else "?peer=" + URLEncoder.encode(peer ?: "", "UTF-8")
        val req = Request.Builder()
            .url("$API_BASE/api/thread$q")
            .header("Authorization", "Bearer $accessToken")
            .header("apikey", SUPABASE_KEY)
            .get()
            .build()
        val text = exec(req)
        val arr = JSONObject(text).arr("messages")
        val out = mutableListOf<Message>()
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out.add(parseMessage(it)) }
        return out
    }

    fun apiGet(action: String): JSONObject {
        refreshIfNeeded()
        val req = Request.Builder()
            .url("$API_BASE/api/$action")
            .header("Authorization", "Bearer $accessToken")
            .header("apikey", SUPABASE_KEY)
            .get()
            .build()
        val text = exec(req)
        return if (text.isNotBlank()) JSONObject(text) else JSONObject()
    }

    fun apiPost(action: String, body: JSONObject): JSONObject {
        refreshIfNeeded()
        val req = Request.Builder()
            .url("$API_BASE/api/$action")
            .header("Authorization", "Bearer $accessToken")
            .header("apikey", SUPABASE_KEY)
            .post(jsonBody(body))
            .build()
        val text = exec(req)
        return if (text.isNotBlank()) JSONObject(text) else JSONObject()
    }

    fun apiMultipart(action: String, fields: Map<String, String>, files: Map<String, UploadFile> = emptyMap()): JSONObject {
        refreshIfNeeded()
        val builder = MultipartBody.Builder().setType(MultipartBody.FORM)
        fields.forEach { (k, v) -> builder.addFormDataPart(k, v) }
        files.forEach { (k, f) -> builder.addFormDataPart(k, f.name, f.bytes.toRequestBody(f.mime.toMediaType())) }
        val req = Request.Builder()
            .url("$API_BASE/api/$action")
            .header("Authorization", "Bearer $accessToken")
            .header("apikey", SUPABASE_KEY)
            .post(builder.build())
            .build()
        val text = exec(req)
        return if (text.isNotBlank()) JSONObject(text) else JSONObject()
    }

    /** Downloads a voice note from the private documents bucket. */
    fun downloadAudio(path: String): ByteArray {
        refreshIfNeeded()
        val encoded = path.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val req = Request.Builder()
            .url("$SUPABASE_URL/storage/v1/object/authenticated/campus-documents/$encoded")
            .header("apikey", SUPABASE_KEY)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        try {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw ApiException("Voice message unavailable")
                val bytes = res.body?.bytes() ?: ByteArray(0)
                if (bytes.size < 64) throw ApiException("Voice message unavailable")
                return bytes
            }
        } catch (e: ApiException) {
            throw e
        } catch (_: IOException) {
            throw ApiException("Voice message unavailable")
        }
    }

    fun downloadDocument(path: String): ByteArray {
        refreshIfNeeded()
        val encoded = path.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val req = Request.Builder()
            .url("$SUPABASE_URL/storage/v1/object/authenticated/campus-documents/$encoded")
            .header("apikey", SUPABASE_KEY)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        try {
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw ApiException("PDF unavailable")
                val bytes = res.body?.bytes() ?: ByteArray(0)
                if (bytes.size < 5 || String(bytes, 0, 5) != "%PDF-") throw ApiException("PDF unavailable")
                return bytes
            }
        } catch (e: ApiException) {
            throw e
        } catch (_: IOException) {
            throw ApiException("PDF unavailable")
        }
    }
}
