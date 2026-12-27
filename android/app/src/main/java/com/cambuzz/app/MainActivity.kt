package com.cambuzz.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.cambuzz.app.ui.CamBuzzRoot

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleAuthIntent(intent)
        handleNotificationIntent(intent)
        setContent { CamBuzzRoot(vm) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val nav = intent?.getStringExtra("alert_nav") ?: return
        vm.handleNotificationIntent(
            nav,
            intent.getStringExtra("alert_peer"),
            intent.getStringExtra("alert_room"),
            intent.getStringExtra("alert_post"),
        )
        intent.removeExtra("alert_nav")
    }

    private fun handleAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme.equals("com.cambuzz.app", ignoreCase = true) && data.host.equals("auth-callback", ignoreCase = true)) {
            vm.completeGoogleRedirect(data)
        }
    }
}
