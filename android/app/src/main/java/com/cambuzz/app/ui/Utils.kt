package com.cambuzz.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Mirrors the web app's safeLink (src/lib/desk.ts): only a plain https link with no
 * embedded credentials is worth opening. Returns null for anything else so callers can
 * drop the link instead of passing a raw, user-controlled value to ACTION_VIEW.
 */
fun safeLink(value: String?): String? {
    if (value.isNullOrBlank()) return null
    return try {
        val uri = Uri.parse(value)
        if (uri.scheme == "https" && uri.userInfo == null && uri.port == -1) value else null
    } catch (_: Exception) {
        null
    }
}

fun openUrl(context: Context, url: String?) {
    if (url.isNullOrBlank()) return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

fun openAuthTab(context: Context, url: String) {
    try {
        val intent = androidx.browser.customtabs.CustomTabsIntent.Builder().setShowTitle(true).build()
        intent.launchUrl(context, Uri.parse(url))
    } catch (_: Exception) {
        openUrl(context, url)
    }
}

fun newCameraUri(context: Context): Uri {
    val dir = java.io.File(context.cacheDir, "camera").apply { mkdirs() }
    val file = java.io.File(dir, "photo-${System.currentTimeMillis()}.jpg")
    return androidx.core.content.FileProvider.getUriForFile(context, "com.cambuzz.app.files", file)
}

fun openPdfFile(context: Context, file: java.io.File) {
    try {
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "com.cambuzz.app.files", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        // No PDF viewer installed. The file stays in the app cache.
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String = "Confirm",
    danger: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(confirm, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ReportDialog(onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report a concern") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text("Your campus administrator will see your name, this report and the reference to the reported content.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(900) },
                    label = { Text("What happened?") },
                    minLines = 3,
                    modifier = Modifier.height(120.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(reason); onDismiss() }, enabled = reason.trim().isNotEmpty()) { Text("Submit report") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
