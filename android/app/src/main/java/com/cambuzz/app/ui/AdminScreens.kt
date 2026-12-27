package com.cambuzz.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cambuzz.app.AppViewModel
import com.cambuzz.app.data.formatDate
import com.cambuzz.app.data.parseIso
import org.json.JSONArray
import org.json.JSONObject

private fun stamp(value: String?): String {
    val millis = parseIso(value)
    if (millis <= 0) return ""
    val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", java.util.Locale.ENGLISH)
    return java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).format(fmt)
}

private fun shortDate(value: String?): String {
    val millis = parseIso(value)
    return if (millis > 0) formatDate(millis) else ""
}

private fun rpcObject(vm: AppViewModel, name: String, params: JSONObject): JSONObject {
    val raw = vm.api.rpc(name, params).trim()
    return if (raw.startsWith("{")) JSONObject(raw) else JSONObject()
}

// =====================================================================
// Campus admin console (mirrors web Admin.svelte)
// =====================================================================

@Composable
fun AdminScreen(vm: AppViewModel) {
    val state = vm.state ?: return
    val context = LocalContext.current
    var overview by remember { mutableStateOf<JSONObject?>(null) }
    var queue by remember { mutableStateOf<JSONArray>(JSONArray()) }
    var view by remember { mutableStateOf("Reports") }
    var query by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var selectedId by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf("") }
    var invitation by remember { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    fun reload() {
        working = true
        vm.task(
            onError = { error = it; working = false },
            block = {
                val ov = rpcObject(vm, "admin_op", JSONObject().put("op", "overview"))
                val rawQueue = vm.api.rpc("student_review", JSONObject().put("op", "queue")).trim()
                val q = if (rawQueue.startsWith("[")) JSONArray(rawQueue) else JSONArray()
                ov to q
            },
        ) { (ov, q) ->
            overview = ov
            queue = q
            working = false
        }
    }

    fun execute(op: String, subject: String? = null, reason: String? = null) {
        if (working) return
        working = true
        error = ""
        vm.task(
            onError = { error = it; working = false },
            block = {
                if (reason != null && subject != null && (op == "Resolve" || op == "Reopen")) {
                    vm.api.rpc(
                        "report_decision",
                        JSONObject().put("operation", op).put("report_id", subject).put("reason", reason.trim()),
                    )
                    ""
                } else {
                    val params = JSONObject().put("op", op)
                    if (subject != null) params.put("subject", subject) else params.put("subject", JSONObject.NULL)
                    val res = rpcObject(vm, "admin_op", params)
                    res.optString("code")
                }
            },
        ) { code ->
            if (op == "Invite" && code.isNotEmpty()) {
                invitation = code
                copied = false
            }
            reload()
        }
    }

    fun review(op: String, entry: JSONObject) {
        if (working) return
        working = true
        error = ""
        vm.task(
            onError = { error = "Could not review this application. Refresh to check its status."; working = false },
            block = {
                val raw = vm.api.rpc(
                    "student_review",
                    JSONObject().put("op", op).put("payload", JSONObject().put("id", entry.optString("id"))),
                ).trim()
                if (op == "photo") raw.trim().trim('"') else ""
            },
        ) { result ->
            working = false
            if (op == "photo") {
                selectedId = entry.optString("id")
                photo = result
            } else {
                selectedId = ""
                photo = ""
                val next = JSONArray()
                for (i in 0 until queue.length()) {
                    val row = queue.optJSONObject(i) ?: continue
                    if (row.optString("id") != entry.optString("id")) next.put(row)
                }
                queue = next
                reload()
            }
        }
    }

    LaunchedEffect(Unit) { reload() }

    if (!state.admin) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text("Campus administrator access is required.", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(10.dp))
            SoftButton("Back to My Hive", onClick = { vm.tab("Hive") })
        }
        return
    }

    val content = state.posts.filter { !it.privateGroup }
    val display = { id: String? -> state.people.firstOrNull { it.id == id }?.name ?: "Former student" }
    val match = { text: String -> text.lowercase().contains(query.trim().lowercase()) }
    val reports = overview?.optJSONArray("reports") ?: JSONArray()
    val views = listOf("Insights", "Applications", "Reports", "Students", "Content", "Invites", "Activity log")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Shield, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.width(6.dp))
                    Text(state.hive, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("Campus admin", style = MaterialTheme.typography.headlineMedium)
            }
            SoftButton("Refresh", onClick = { if (!working) reload() }, enabled = !working)
        }
        Spacer(Modifier.height(12.dp))

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Students", state.people.size.toString(), Modifier.width(130.dp))
            MetricTile("Campus posts", content.size.toString(), Modifier.width(130.dp))
            MetricTile("Open reports", reports.let { r -> (0 until r.length()).count { r.optJSONObject(it)?.optString("resolved_at").isNullOrEmpty() || r.optJSONObject(it)?.isNull("resolved_at") == true } }.toString(), Modifier.width(130.dp))
            MetricTile("Active invites", overview?.optInt("invites")?.toString() ?: "…", Modifier.width(130.dp))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            views.forEach { v ->
                Chip(
                    when {
                        v == "Applications" -> "Applications (${queue.length()})"
                        else -> v
                    },
                    view == v,
                    onClick = { selectedId = ""; photo = ""; view = v; query = "" },
                )
            }
        }
        if (error.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
                Text(error, Modifier.padding(10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        if (overview == null) {
            Spacer(Modifier.height(10.dp))
            Text(if (working) "Loading campus records…" else "No campus records yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Spacer(Modifier.height(12.dp))
            if (view == "Students" || view == "Content") {
                SearchBox(query, { query = it }, "Search ${view.lowercase()}")
                Spacer(Modifier.height(8.dp))
            }
            when (view) {
                "Insights" -> {
                    Text("Campus activity", style = MaterialTheme.typography.titleMedium)
                    Text("Based on the visible campus content. Counts exclude private groups.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf("Hive", "Events", "Clubs", "Market").forEach { kind ->
                        val items = content.filter { it.kind == kind }
                        val week = items.count { System.currentTimeMillis() - it.created < 7 * 86400000L }
                        Panel { Text("$kind · ${items.size} total · $week in the last week", style = MaterialTheme.typography.bodyMedium) }
                    }
                    Text("Event registrations", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                    val events = content.filter { it.kind == "Events" }
                    if (events.isEmpty()) Text("No events yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    events.forEach { e ->
                        Panel(onClick = { vm.openPost(e) }) {
                            Text("${e.title} · ${state.marks.count { it.post == e.id && it.kind == "going" }} going", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Text("Club membership", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                    val clubs = content.filter { it.kind == "Clubs" }
                    if (clubs.isEmpty()) Text("No clubs yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    clubs.forEach { c ->
                        Panel(onClick = { vm.openPost(c) }) {
                            Text("${c.title} · ${1 + state.marks.count { it.post == c.id && it.kind == "join" }} members", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                "Applications" -> {
                    Text("Student applications", style = MaterialTheme.typography.titleMedium)
                    if (queue.length() == 0) Text("No applications awaiting review.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    for (i in 0 until queue.length()) {
                        val entry = queue.optJSONObject(i) ?: continue
                        val id = entry.optString("id")
                        Panel {
                            Text(
                                "${stamp(entry.optString("submitted"))} · ${if (entry.optBoolean("invited")) "Invite used" else "Open registration"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text("${entry.optString("name")} · @${entry.optString("username")}", style = MaterialTheme.typography.titleSmall)
                            Text("Roll number ${entry.optString("roll")} · ${entry.optString("department")}", style = MaterialTheme.typography.bodySmall)
                            Text("Year ${entry.optInt("year")} · Semester ${entry.optInt("semester")}", style = MaterialTheme.typography.bodySmall)
                            if (selectedId == id && photo.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                AsyncImage(
                                    model = "data:image/webp;base64,$photo",
                                    contentDescription = "Student ID for ${entry.optString("name")}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PrimaryButton("Approve", onClick = {
                                        confirmAction = "Approve ${entry.optString("name")}? The ID photo will be removed." to { review("approve", entry) }
                                    }, enabled = !working)
                                    SoftButton("Reject", onClick = {
                                        confirmAction = "Reject ${entry.optString("name")}? The ID photo will be removed." to { review("reject", entry) }
                                    }, enabled = !working)
                                    SoftButton("Hide ID", onClick = { selectedId = ""; photo = "" }, enabled = !working)
                                }
                            } else {
                                Spacer(Modifier.height(8.dp))
                                SoftButton("Review ID", onClick = { review("photo", entry) }, enabled = !working)
                            }
                        }
                    }
                }
                "Reports" -> {
                    if (reports.length() == 0) Text("No reports to review.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    for (i in 0 until reports.length()) {
                        val r = reports.optJSONObject(i) ?: continue
                        val id = r.optString("id")
                        val resolved = r.optString("resolved_at").isNotEmpty()
                        val linked = content.firstOrNull { it.id == r.optString("post") }
                        Panel {
                            Text(
                                "${display(r.optString("actor"))} · ${stamp(r.optString("created_at"))} · ${if (resolved) "Resolved" else "Open"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                if (r.optString("target").isNotEmpty()) display(r.optString("target")) else linked?.title ?: "Reported content",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(r.optString("body"), style = MaterialTheme.typography.bodyMedium)
                            if (linked != null) {
                                TextButton(onClick = { vm.openPost(linked) }, contentPadding = PaddingValues(0.dp)) { Text("View reported post") }
                            }
                            val audit = overview?.optJSONArray("audit") ?: JSONArray()
                            for (j in 0 until audit.length()) {
                                val log = audit.optJSONObject(j) ?: continue
                                if (log.optString("subject") == id) {
                                    Text(
                                        "${stamp(log.optString("logged_at"))} · ${display(log.optString("actor"))} · ${log.optString("action")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            AppTextField(
                                "Decision note · admins only",
                                notes[id] ?: "",
                                { notes = notes + (id to it) },
                                Modifier.fillMaxWidth(),
                                placeholder = "Explain this decision",
                                maxLength = 240,
                            )
                            Spacer(Modifier.height(6.dp))
                            SoftButton(
                                if (resolved) "Reopen" else "Resolve",
                                onClick = {
                                    confirmAction = "${if (resolved) "Reopen" else "Resolve"} this report? This action will be logged." to {
                                        execute(if (resolved) "Reopen" else "Resolve", id, notes[id] ?: "")
                                    }
                                },
                                enabled = !working && !(notes[id] ?: "").trim().isEmpty(),
                            )
                        }
                    }
                }
                "Students" -> {
                    val people = state.people.filter { match(it.name) }
                    if (people.isEmpty()) Text("No students found.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    people.forEach { p ->
                        Panel {
                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                (if (p.id == state.me) "Administrator" else if (p.official) "Official publisher" else "Student") + " · " + p.id.take(8),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (p.id != state.me) {
                                Spacer(Modifier.height(6.dp))
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (p.alumniYear != null || (p.details["year"] == "4" && p.details["semester"] == "8")) {
                                        val restore = p.alumniYear != null
                                        SoftButton(if (restore) "Restore student status" else "Confirm graduation", onClick = {
                                            confirmAction = (
                                                if (restore) "Restore student status for ${p.name}? This changes their badge and keeps campus access."
                                                else "Confirm graduation this year for ${p.name}? This changes their badge and keeps campus access."
                                                ) to {
                                                working = true
                                                vm.task(
                                                    onError = { error = "Unable to change graduation status."; working = false },
                                                    block = {
                                                        vm.api.rpc(
                                                            "community_action",
                                                            JSONObject().put("op", if (restore) "restore" else "graduate").put("subject", p.id),
                                                        )
                                                    },
                                                ) { working = false; reload() }
                                            }
                                        }, enabled = !working)
                                    }
                                    SoftButton(if (p.official) "Revoke official status" else "Verify publisher", onClick = {
                                        val op = if (p.official) "Unverify" else "Verify"
                                        confirmAction = "$op this entry? This action will be logged." to { execute(op, p.id) }
                                    }, enabled = !working)
                                }
                            }
                        }
                    }
                }
                "Content" -> {
                    val hidden = overview?.optJSONArray("hidden") ?: JSONArray()
                    for (i in 0 until hidden.length()) {
                        val h = hidden.optJSONObject(i) ?: continue
                        val title = h.optString("title")
                        if (!match(title)) continue
                        Panel {
                            Text("Hidden", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(title, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            SoftButton("Restore", onClick = {
                                confirmAction = "Restore this entry? This action will be logged." to { execute("Restore", h.optString("id")) }
                            }, enabled = !working)
                        }
                    }
                    content.filter { match(it.title + " " + display(it.owner)) }.forEach { p ->
                        Panel {
                            Text("${p.kind} · ${display(p.owner)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(p.title, style = MaterialTheme.typography.titleSmall)
                            Text(p.body, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(6.dp))
                            SoftButton("Hide", onClick = {
                                confirmAction = "Hide this entry? This action will be logged." to { execute("Hide", p.id) }
                            }, enabled = !working)
                        }
                    }
                }
                "Invites" -> {
                    Text("Invite a student", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Each code works once for a verified email and expires in seven days. Share it privately. All applicants still need approval.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton("Generate invite", onClick = { execute("Invite") }, enabled = !working)
                    if (invitation.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Panel {
                            Text(invitation, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            SoftButton(if (copied) "Copied" else "Copy", onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("CamBuzz invite", invitation))
                                copied = true
                            })
                        }
                    }
                }
                else -> {
                    val audit = overview?.optJSONArray("audit") ?: JSONArray()
                    if (audit.length() == 0) Text("No recent actions.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    for (i in 0 until audit.length()) {
                        val log = audit.optJSONObject(i) ?: continue
                        Panel {
                            Text(
                                "${stamp(log.optString("logged_at"))} · ${display(log.optString("actor"))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(log.optString("action"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            val subject = log.optString("subject")
                            if (subject.isNotEmpty()) Text(display(subject), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }

    confirmAction?.let { (message, action) ->
        ConfirmDialog(
            title = "Campus admin",
            text = message,
            confirm = "Confirm",
            onConfirm = {
                confirmAction = null
                action()
            },
            onDismiss = { confirmAction = null },
        )
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = modifier) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp).then(
            if (onClick != null) Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick) else Modifier,
        ),
    ) {
        Column(Modifier.padding(14.dp)) { content() }
    }
}
// =====================================================================
// Main administrator console (mirrors web Platform.svelte)
// =====================================================================

private data class PlatformCollege(
    val id: String,
    val name: String,
    val city: String,
    val website: String,
    val status: String,
    val students: Int,
    val pending: Int,
    val admin: String,
    val email: String,
    val adminId: String,
    val until: String,
    val reserved: String,
    val expires: String,
)

private fun parseCollege(o: JSONObject) = PlatformCollege(
    id = o.optString("id"),
    name = o.optString("name"),
    city = o.optString("city"),
    website = o.optString("website"),
    status = o.optString("status"),
    students = o.optInt("students"),
    pending = o.optInt("pending"),
    admin = o.optString("admin"),
    email = o.optString("email"),
    adminId = o.optString("adminId"),
    until = o.optString("until"),
    reserved = o.optString("reserved"),
    expires = o.optString("expires"),
)

private fun collegeRequestParams(op: String, args: JSONObject): JSONObject =
    JSONObject().put("op", op).put("args", args)

@Composable
fun PlatformScreen(vm: AppViewModel) {
    val context = LocalContext.current
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var tab by remember { mutableStateOf("Colleges") }
    var selectedId by remember { mutableStateOf("") }
    var reviewRequest by remember { mutableStateOf<JSONObject?>(null) }
    var query by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var issue by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }
    var candidates by remember { mutableStateOf<JSONArray>(JSONArray()) }
    var search by remember { mutableStateOf("") }
    var nominee by remember { mutableStateOf("") }
    var mail by remember { mutableStateOf("") }
    var confirmAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    fun load() {
        if (busy) return
        busy = true
        issue = ""
        notice = ""
        vm.task(
            onError = { issue = it; busy = false },
            block = { rpcObject(vm, "college_control", collegeRequestParams("overview", JSONObject())) },
        ) { result ->
            data = result
            busy = false
        }
    }

    fun reset(next: String, id: String = "", request: JSONObject? = null) {
        selectedId = id
        tab = next
        reviewRequest = request
        notice = ""
        issue = ""
        search = ""
        mail = ""
        nominee = ""
        query = ""
        candidates = JSONArray()
    }

    fun call(op: String, args: JSONObject, onResult: (JSONObject) -> Unit) {
        if (busy) return
        busy = true
        issue = ""
        notice = ""
        vm.task(
            onError = { issue = it; busy = false },
            block = { rpcObject(vm, "college_control", collegeRequestParams(op, args)) },
        ) { result ->
            busy = false
            onResult(result)
        }
    }

    fun apply(op: String, args: JSONObject, confirmText: String, success: String) {
        if (busy) return
        confirmAction = confirmText to {
            call(op, args) { saved ->
                reset(if (op == "decline") "Requests" else "Colleges", saved.optString("id"))
                notice = success
                call("overview", JSONObject()) { result ->
                    data = result
                    notice = success
                }
            }
        }
    }

    fun find() {
        val current = selectedId
        if (busy || current.isEmpty()) return
        busy = true
        issue = ""
        notice = ""
        candidates = JSONArray()
        nominee = ""
        vm.task(
            onError = { issue = it; busy = false },
            block = {
                val raw = vm.api.rpc(
                    "college_control",
                    collegeRequestParams("candidates", JSONObject().put("college", current).put("search", search.trim())),
                ).trim()
                if (raw.startsWith("[")) JSONArray(raw) else JSONArray()
            },
        ) { result ->
            busy = false
            candidates = result
            if (result.length() == 0) issue = "No members found in this college."
        }
    }

    LaunchedEffect(Unit) { load() }

    val colleges = remember(data) {
        val arr = data?.optJSONArray("colleges") ?: JSONArray()
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let { o -> parseCollege(o) } }
    }
    val requests = remember(data) {
        val arr = data?.optJSONArray("requests") ?: JSONArray()
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }
    val audit = remember(data) {
        val arr = data?.optJSONArray("audit") ?: JSONArray()
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }
    val current = colleges.firstOrNull { it.id == selectedId }
    val expiring = colleges.filter { c -> c.until.isEmpty() || (parseIso(c.until).let { it > 0 && it - System.currentTimeMillis() < 30 * 86400000L }) }

    fun back() {
        if (vm.phase == "registration") vm.tab("Hive") else if (!vm.back()) vm.tab("Hive")
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            SoftButton("Back to CamBuzz", onClick = { back() }, enabled = !busy)
            SoftButton("Refresh", onClick = { load() }, enabled = !busy)
        }
        Spacer(Modifier.height(10.dp))
        Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFFFFE37E)) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Shield, null, Modifier.size(16.dp), tint = Color(0xFF51421A))
                    Spacer(Modifier.width(6.dp))
                    Text("Main administrator", style = MaterialTheme.typography.labelMedium, color = Color(0xFF51421A))
                }
                Spacer(Modifier.height(6.dp))
                Text("College management", style = MaterialTheme.typography.headlineMedium, color = Ink)
                Text("Manage campus access, requests and annual appointments.", style = MaterialTheme.typography.bodyMedium, color = Ink)
                Spacer(Modifier.height(10.dp))
                PrimaryButton("Add college", onClick = { reset("Add college") }, enabled = !busy)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (notice.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(notice, Modifier.padding(10.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (issue.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(issue, Modifier.padding(10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        if (busy) {
            Text("Updating colleges…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))
        }
        if (data != null) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Colleges" to colleges.size,
                    "Requests" to requests.size,
                    "Term review" to expiring.size,
                    "Activity" to audit.size,
                ).forEach { (name, count) ->
                    Chip("$name $count", tab == name, onClick = { reset(name) })
                }
            }
            when {
                tab == "Add college" || tab == "Edit" || tab == "Review" -> {
                    val baseId = reviewRequest?.optString("id") ?: current?.id
                    var name by remember(baseId, tab) { mutableStateOf(reviewRequest?.optString("name") ?: current?.name ?: "") }
                    var city by remember(baseId, tab) { mutableStateOf(reviewRequest?.optString("city") ?: current?.city ?: "") }
                    var website by remember(baseId, tab) { mutableStateOf(reviewRequest?.optString("website") ?: current?.website ?: "") }
                    Panel {
                        Text(
                            if (reviewRequest != null) "Review college request" else if (current != null) "Edit college" else "New college",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (reviewRequest != null) {
                            val r = reviewRequest
                            Text(
                                "Submitted by ${r?.optString("contact")} · ${shortDate(r?.optString("submitted"))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Confirm the institution independently. Approval creates the college and gives the requester no administrative rights.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        AppTextField("Official college name", name, { name = it }, Modifier.fillMaxWidth(), maxLength = 140)
                        Spacer(Modifier.height(8.dp))
                        AppTextField("City or campus", city, { city = it }, Modifier.fillMaxWidth(), maxLength = 80)
                        Spacer(Modifier.height(8.dp))
                        AppTextField("Official website", website, { website = it }, Modifier.fillMaxWidth(), placeholder = "https://", maxLength = 240, keyboardType = KeyboardType.Uri)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton(
                                when {
                                    reviewRequest != null -> "Approve and create"
                                    current != null -> "Save changes"
                                    else -> "Create college"
                                },
                                onClick = {
                                    val args = JSONObject().put("name", name.trim()).put("city", city.trim()).put("website", website.trim())
                                    if (reviewRequest != null) {
                                        args.put("request", reviewRequest?.optString("id"))
                                        apply("approve", args, "Approve ${name.trim()} in ${city.trim()}?", "College created. Assign its first administrator below.")
                                    } else if (current != null) {
                                        args.put("college", current.id)
                                        apply("edit", args, "Update ${name.trim()} in ${city.trim()}?", "College details saved.")
                                    } else {
                                        apply("create", args, "Create ${name.trim()} in ${city.trim()}?", "College created. Assign its first administrator below.")
                                    }
                                },
                                enabled = !busy,
                            )
                            SoftButton("Cancel", onClick = { reset(if (reviewRequest != null) "Requests" else "Colleges", selectedId) }, enabled = !busy)
                        }
                    }
                }
                tab == "Requests" -> {
                    if (requests.isEmpty()) Text("No college requests awaiting review.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    requests.forEach { r ->
                        Panel {
                            Text(
                                "${shortDate(r.optString("submitted"))} · ${r.optString("city")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(r.optString("name"), style = MaterialTheme.typography.titleMedium)
                            Text("${r.optString("website")} · ${r.optString("contact")}", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton("Review request", onClick = { reset("Review", "", r) }, enabled = !busy)
                                SoftButton("Decline", onClick = {
                                    apply(
                                        "decline",
                                        JSONObject().put("request", r.optString("id")),
                                        "Decline ${r.optString("name")}?",
                                        "Request declined.",
                                    )
                                }, enabled = !busy)
                            }
                        }
                    }
                }
                tab == "Activity" -> {
                    if (audit.isEmpty()) Text("No changes yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    audit.forEach { item ->
                        Panel {
                            Text(
                                "${stamp(item.optString("logged_at"))} · ${item.optString("name").ifEmpty { "College request" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(item.optString("action"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            val detail = item.optString("detail")
                            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                current != null -> {
                    SoftButton("All colleges", onClick = { reset("Colleges") }, enabled = !busy)
                    Spacer(Modifier.height(6.dp))
                    Panel {
                        Text("${current.city.ifEmpty { "Campus" }} · ${current.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(current.name, style = MaterialTheme.typography.titleLarge)
                        // Only plain https links without embedded credentials or ports may be
                        // opened from a stored value (see safeLink in Utils.kt); everything
                        // else is shown as text but never launched.
                        val safeWebsite = safeLink(current.website)
                        if (safeWebsite != null) {
                            TextButton(onClick = { openUrl(context, safeWebsite) }, contentPadding = PaddingValues(0.dp)) { Text(current.website) }
                        } else if (current.website.isNotEmpty()) {
                            Text(current.website, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${current.students} members · ${current.pending} pending applications", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        SoftButton("Edit details", onClick = { reset("Edit", current.id) }, enabled = !busy)
                    }
                    Panel {
                        Text("Campus access", style = MaterialTheme.typography.titleMedium)
                        Text(
                            when (current.status) {
                                "suspended" -> "Suspended. Members cannot access the campus."
                                "paused" -> "New registrations paused. Existing members retain access."
                                else -> if (current.adminId.isNotEmpty()) "Open for student registration." else "Waiting for an active administrator. Registration is hidden."
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("open" to "Open campus", "paused" to "Pause admissions", "suspended" to "Suspend campus").forEach { (op, label) ->
                                if (current.status != op) {
                                    SoftButton(label, onClick = {
                                        apply(
                                            op,
                                            JSONObject().put("college", current.id),
                                            "$label for ${current.name}?" + (if (op == "suspended") " All members will lose online campus access until restored." else ""),
                                            "Campus access updated.",
                                        )
                                    }, enabled = !busy)
                                }
                            }
                        }
                    }
                    Panel {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CalendarMonth, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Annual leadership", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (current.adminId.isNotEmpty() && current.until.isNotEmpty()) {
                            Text(current.admin, style = MaterialTheme.typography.titleMedium)
                            Text(current.email, style = MaterialTheme.typography.bodySmall)
                            Text("Term ends ${shortDate(current.until)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SoftButton("Renew for one year", onClick = {
                                    apply(
                                        "appoint",
                                        JSONObject().put("college", current.id).put("student", current.adminId),
                                        "Start a new one-year term today for ${current.email}? This cancels any reservation.",
                                        "Term renewed for one year.",
                                    )
                                }, enabled = !busy)
                                SoftButton("Revoke access", onClick = {
                                    apply(
                                        "revoke",
                                        JSONObject().put("college", current.id).put("student", current.adminId),
                                        "Revoke campus admin privileges and cancel pending handovers at ${current.name}? Admissions will stop.",
                                        "Administrator removed.",
                                    )
                                }, enabled = !busy)
                            }
                        } else {
                            Text("Administrator needed", style = MaterialTheme.typography.titleMedium)
                        }
                        if (current.reserved.isNotEmpty() && current.expires.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Reserved for ${current.reserved} until ${shortDate(current.expires)}", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(4.dp))
                            SoftButton("Cancel reservation", onClick = {
                                apply("cancel", JSONObject().put("college", current.id), "Cancel this reservation?", "Reservation cancelled.")
                            }, enabled = !busy)
                        }
                    }
                    Panel {
                        Text("Choose a campus administrator", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "An appointment runs for one year. A new administrator replaces the current one immediately upon activation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        AppTextField("Find an existing member", search, { search = it }, Modifier.fillMaxWidth(), placeholder = "Name or username", maxLength = 60)
                        Spacer(Modifier.height(6.dp))
                        SoftButton("Find members", onClick = { find() }, enabled = !busy)
                        if (candidates.length() > 0) {
                            val options = listOf("" to "Select a member") + (0 until candidates.length()).mapNotNull { i ->
                                val c = candidates.optJSONObject(i) ?: return@mapNotNull null
                                val u = c.optString("username")
                                c.optString("id") to (c.optString("display_name") + if (u.isNotEmpty()) " @$u" else " " + c.optString("id").take(8))
                            }
                            Spacer(Modifier.height(8.dp))
                            SelectField("Member", nominee, options, { nominee = it }, Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            PrimaryButton("Appoint now", onClick = {
                                val picked = options.firstOrNull { it.first == nominee }?.second ?: ""
                                apply(
                                    "appoint",
                                    JSONObject().put("college", current.id).put("student", nominee),
                                    "Appoint $picked at ${current.name} for one year?",
                                    "Administrator appointed.",
                                )
                            }, enabled = !busy && nominee.isNotEmpty())
                        }
                        Spacer(Modifier.height(10.dp))
                        AppTextField("Or reserve by verified email", mail, { mail = it }, Modifier.fillMaxWidth(), placeholder = "admin@college.edu", maxLength = 254, keyboardType = KeyboardType.Email)
                        Text(
                            "Ask the nominee to sign in or create an account with this address within 14 days. No invitation email is sent.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        PrimaryButton("Reserve role", onClick = {
                            apply(
                                "reserve",
                                JSONObject().put("college", current.id).put("email", mail.trim()),
                                "Reserve the administrator role at ${current.name} for ${mail.trim()}? This replaces any existing reservation.",
                                "Reserved for 14 days. Ask the nominee to sign in with the verified address.",
                            )
                        }, enabled = !busy && mail.trim().contains("@"))
                    }
                }
                else -> {
                    if (tab == "Term review") {
                        Text(
                            "Vacancies and terms ending in the next 30 days. Renew or appoint a successor to keep admissions open.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AppTextField("Search colleges", query, { query = it }, Modifier.fillMaxWidth(), placeholder = "College name or city")
                    Spacer(Modifier.height(8.dp))
                    val list = (if (tab == "Term review") expiring else colleges).filter {
                        (it.name + " " + it.city).lowercase().contains(query.trim().lowercase())
                    }
                    if (list.isEmpty()) {
                        Text(
                            if (tab == "Term review") "No matching terms need review." else "No matching colleges.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    list.forEach { c ->
                        Panel(onClick = { if (!busy) reset("Colleges", c.id) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.School, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(5.dp))
                                Text("${c.city.ifEmpty { "Campus" }} · ${c.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(c.name, style = MaterialTheme.typography.titleMedium)
                            Text("${c.students} members · ${c.pending} pending", style = MaterialTheme.typography.bodySmall)
                            Text(
                                if (c.until.isNotEmpty()) "Term ends ${shortDate(c.until)} · ${c.admin}" else "No active admin${if (c.reserved.isNotEmpty()) " · reserved for ${c.reserved}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }

    confirmAction?.let { (message, action) ->
        ConfirmDialog(
            title = "College management",
            text = message,
            confirm = "Confirm",
            onConfirm = {
                confirmAction = null
                action()
            },
            onDismiss = { confirmAction = null },
        )
    }
}

