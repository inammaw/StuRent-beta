package com.cambuzz.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.cambuzz.app.data.ApiClient
import com.cambuzz.app.data.NotifyCenter

/** Starts the alert service again after a phone restart, when the student is signed in. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        try {
            val notifyPrefs = context.getSharedPreferences("cambuzz_notify", Context.MODE_PRIVATE)
            if (!notifyPrefs.getBoolean("enabled", true)) return
            if (!NotifyCenter.allowed(context)) return
            if (!ApiClient(context).signedIn) return
            AlertService.start(context)
        } catch (_: Exception) {
        }
    }
}
