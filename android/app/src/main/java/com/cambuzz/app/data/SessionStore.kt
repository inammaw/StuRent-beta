package com.cambuzz.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Holds the sign-in secrets in an encrypted preferences file.
 *
 * A refresh token is the long-lived credential of the account, so it is not kept in ordinary
 * preferences, where it sits unencrypted in a predictable file. The non-secret campus fields
 * (account id, email, expiry) stay in plain preferences because encrypting them buys nothing
 * and makes the launch-time read slower.
 *
 * If the encrypted store cannot be opened, tokens are kept for this session only and are never
 * written in the clear. The student signs in again on the next launch, which is preferable to
 * silently downgrading the credential that guards private messages.
 */
class SessionStore(context: Context) {

    companion object {
        private val SECRET_KEYS = arrayOf("access_token", "refresh_token", "google_verifier")
    }

    private val plain = context.getSharedPreferences("cambuzz_session", Context.MODE_PRIVATE)

    private val secure: SharedPreferences? = try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "cambuzz_session_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (_: Exception) {
        null
    }

    init {
        // Installs made before this change kept the tokens in plain preferences. Move them and
        // delete the plaintext copies rather than leaving both behind.
        val target = secure
        if (target != null) {
            for (key in SECRET_KEYS) {
                val legacy = plain.getString(key, null) ?: continue
                target.edit().putString(key, legacy).apply()
                plain.edit().remove(key).apply()
            }
        }
    }

    fun secret(key: String): String? {
        val store = secure ?: return null
        return try {
            store.getString(key, null)
        } catch (_: Exception) {
            // Undecryptable contents mean the store no longer belongs to this install.
            try {
                store.edit().remove(key).apply()
            } catch (_: Exception) {
            }
            null
        }
    }

    fun putSecret(key: String, value: String?) {
        val store = secure ?: return
        try {
            if (value == null) store.edit().remove(key).apply()
            else store.edit().putString(key, value).apply()
        } catch (_: Exception) {
        }
    }

    fun clearSecrets() {
        val store = secure ?: return
        try {
            store.edit().clear().apply()
        } catch (_: Exception) {
        }
    }

    fun plainString(key: String, fallback: String?): String? = plain.getString(key, fallback)

    fun putPlain(key: String, value: String?) {
        if (value == null) plain.edit().remove(key).apply()
        else plain.edit().putString(key, value).apply()
    }

    fun plainLong(key: String, fallback: Long): Long = plain.getLong(key, fallback)

    fun putPlainLong(key: String, value: Long) {
        plain.edit().putLong(key, value).apply()
    }

    /** Removes every stored value, encrypted and plain. */
    fun wipe() {
        clearSecrets()
        plain.edit().clear().apply()
    }
}
