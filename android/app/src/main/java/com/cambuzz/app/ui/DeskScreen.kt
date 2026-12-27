package com.cambuzz.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cambuzz.app.AppViewModel
import com.cambuzz.app.data.Entry
import com.cambuzz.app.data.localDateKey
import java.util.Locale
import java.util.UUID

private val dayNames = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
private val deskTools = listOf("Timetable", "Tasks", "Attendance", "Grades", "Searches", "Stars")
private val toolDescriptions = listOf(
    "Weekly class schedule", "Assignments and exams", "Track your attendance",
    "SGPA and CGPA", "Saved campus searches", "Starred messages",
)

fun attendanceText(a: Int, n: Int, target: Int): String {
    if (n < 0 || a < 0 || a > n || target <= 0 || target > 100) return "Check attendance figures."
    val pct = if (n > 0) String.format(Locale.US, "%.1f%%", a * 100.0 / n) else "No classes yet"
    val need = target * n - 100 * a
    val msg = when {
        n == 0 -> "Mark your first class"
        need <= 0 -> "${(-need) / target} classes can be missed"
        target == 100 -> "100% is no longer possible"
        else -> "Attend the next ${Math.ceil(need.toDouble() / (100 - target)).toInt()} classes"
    }
    return "$pct · $msg"
}

fun gpaText(rows: List<Entry>): String {
    val credits = rows.sumOf { it.data["credits"]?.toDoubleOrNull() ?: 0.0 }
    if (credits == 0.0) return "—"
    val weighted = rows.sumOf { (it.data["credits"]?.toDoubleOrNull() ?: 0.0) * (it.data["points"]?.toDoubleOrNull() ?: 0.0) }
    return String.format(Locale.US, "%.2f", weighted / credits)
}

@Composable
fun DeskScreen(vm: AppViewModel, initialTab: String) {
    val state = vm.state ?: return
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    var q by remember { mutableStateOf("") }
    var pastClosed by remember { mutableStateOf(false) }
    var localError by remember(tab) { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Entry?>(null) }

    // Tool form state
    var label by remember(tab) { mutableStateOf("") }
    var day by remember(tab) { mutableStateOf("1") }
    var startTime by remember(tab) { mutableStateOf("") }
    var endTime by remember(tab) { mutableStateOf("") }
    var room by remember(tab) { mutableStateOf("") }
    var dueDate by remember(tab) { mutableStateOf("") }
    var taskType by remember(tab) { mutableStateOf("Assignment") }
    var attended by remember(tab) { mutableStateOf("0") }
    var totalClasses by remember(tab) { mutableStateOf("0") }
    var target by remember(tab) { mutableStateOf("75") }
    var credits by remember(tab) { mutableStateOf("") }
    var points by remember(tab) { mutableStateOf("") }
    var term by remember(tab) { mutableStateOf("1") }

    val posts = state.posts.filter { !it.privateGroup }
    val todayKey = localDateKey(System.currentTimeMillis())
    fun ended(info: Map<String, String>): Boolean = info["closed"] == "true" || ((info["due"] ?: "9999") < todayKey)
    val needle = q.trim().lowercase().removePrefix("@").removePrefix("#")
    fun match(vararg parts: String?): Boolean = if (needle.isEmpty()) true else parts.joinToString(" ").lowercase().contains(needle)
    fun switchTab(t: String) {
        tab = t
        q = ""
        localError = ""
        pastClosed = false
    }

    val results = posts.filter { p ->
        (tab.isEmpty() || (p.iv("board") == tab && (pastClosed || !ended(p.info)))) &&
            match(p.title, p.body, p.place, p.tag, p.iv("subject"), p.iv("board"), p.iv("location"), p.iv("skills"))
    }
    val people = if (tab.isEmpty() && needle.isNotEmpty()) {
        state.people.filter { match(it.name, it.username, it.details["department"], it.details["interests"], it.details["skills"]) }
    } else emptyList()
    val mine = vm.entries.filter { it.section == tab }
        .sortedBy { r -> r.data["date"]?.takeIf { it.isNotEmpty() } ?: ((r.data["day"] ?: "") + (r.data["time"] ?: "") + r.label) }

    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (tab.isNotEmpty()) {
            item { SoftButton("← Campus desk", onClick = { switchTab("") }) }
        }
        item { Text(tab.ifEmpty { "Campus desk" }, style = MaterialTheme.typography.headlineMedium) }
        if (vm.entriesProblem != null) {
            item { Text(vm.entriesProblem ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }

        if (tab !in deskTools) {
            item {
                SearchBox(q, { q = it }, if (tab.isEmpty()) "Search people, clubs, events, posts and listings" else "Search $tab")
            }
            if (tab.isEmpty() && needle.isEmpty()) {
                item { Text("Academic hub", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp)) }
                items(deskTools) { tool ->
                    val index = deskTools.indexOf(tool)
                    ClickableCard(onClick = { switchTab(tool) }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(tool, style = MaterialTheme.typography.titleSmall)
                                Text(toolDescriptions[index], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item { Text("Campus boards", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(campusBoards) { b ->
                    val open = posts.count { it.iv("board") == b && !ended(it.info) }
                    ClickableCard(onClick = { switchTab(b) }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(b, style = MaterialTheme.typography.titleSmall)
                                Text("$open open", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                if (tab.isEmpty() && q.length <= 120 && q.isNotBlank()) {
                    val saved = vm.entries.any { it.section == "Searches" && it.label == q }
                    item {
                        SoftButton(
                            if (saved) "Search saved" else "Save search",
                            onClick = { vm.saveEntry(Entry(UUID.randomUUID().toString(), q, "Searches", emptyMap())) },
                            enabled = !saved && !vm.busy,
                        )
                    }
                }
                if (tab.isNotEmpty()) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            PrimaryButton("Post here", onClick = { vm.compose("Hive", board = tab) })
                            SoftButton(if (pastClosed) "Open only" else "Include closed", onClick = { pastClosed = !pastClosed }, selected = pastClosed)
                        }
                    }
                }
                items(people, key = { "person-" + it.id }) { u ->
                    ClickableCard(onClick = { vm.openProfile(u.id) }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(u, 36.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(u.name, style = MaterialTheme.typography.titleSmall)
                                Text(if (!u.username.isNullOrEmpty()) "@${u.username}" else "Student", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (results.isEmpty() && people.isEmpty()) {
                    item { EmptyState(if (q.isNotEmpty()) "No matches. Try a different search." else "Nothing here yet. Start the board with a post.") }
                }
                items(results, key = { "post-" + it.id }) { p ->
                    ClickableCard(onClick = { vm.openPost(p) }) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                "${p.iv("board") ?: p.kind} · ${p.tag}" + if (!p.iv("board").isNullOrEmpty() && ended(p.info)) " · Closed" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(p.title, style = MaterialTheme.typography.titleSmall)
                            val line = listOfNotNull(p.iv("location"), p.iv("skills"), p.iv("subject"), p.iv("due")).joinToString(" · ")
                            if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            item { Text("Private to you · Synced to your account", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (tab == "Grades") {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("CGPA ${gpaText(mine)} · SGPA ${gpaText(mine.filter { it.data["term"] == term })}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        SelectField("", term, (1..8).map { it.toString() to "Semester $it" }, { term = it }, Modifier.width(150.dp))
                    }
                }
                item { Text("Credit-weighted estimate on a 10-point scale.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (tab == "Stars") {
                item { Text("Star a message from a conversation to keep its text here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else if (tab == "Searches") {
                item { Text("Save a search from Campus desk to run it again.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                item {
                    Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextField(if (tab == "Tasks") "Task" else "Subject", label, { label = it }, Modifier.fillMaxWidth(), maxLength = 100)
                            when (tab) {
                                "Timetable" -> {
                                    SelectField("Day", day, dayNames.mapIndexed { i, d -> i.toString() to d }, { day = it }, Modifier.fillMaxWidth())
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AppTextField("Starts (HH:MM)", startTime, { startTime = it.take(5) }, Modifier.weight(1f), placeholder = "09:00")
                                        AppTextField("Ends (HH:MM)", endTime, { endTime = it.take(5) }, Modifier.weight(1f), placeholder = "10:00")
                                    }
                                    AppTextField("Room", room, { room = it }, Modifier.fillMaxWidth(), maxLength = 50)
                                }
                                "Tasks" -> {
                                    DateOnlyField("Due date", dueDate, { dueDate = it }, Modifier.fillMaxWidth())
                                    SelectField("Type", taskType, listOf("Assignment", "Exam", "Project", "Personal").map { it to it }, { taskType = it }, Modifier.fillMaxWidth())
                                }
                                "Attendance" -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AppTextField("Attended", attended, { attended = it.filter { c -> c.isDigit() }.take(5) }, Modifier.weight(1f))
                                        AppTextField("Total classes", totalClasses, { totalClasses = it.filter { c -> c.isDigit() }.take(5) }, Modifier.weight(1f))
                                    }
                                    AppTextField("Target %", target, { target = it.filter { c -> c.isDigit() }.take(3) }, Modifier.fillMaxWidth())
                                }
                                "Grades" -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AppTextField("Credits", credits, { credits = it.filter { c -> c.isDigit() || c == '.' }.take(5) }, Modifier.weight(1f))
                                        AppTextField("Grade points", points, { points = it.filter { c -> c.isDigit() || c == '.' }.take(5) }, Modifier.weight(1f))
                                    }
                                    Text("Adds to Semester $term. Change the semester above the list.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (localError.isNotEmpty()) Text(localError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            PrimaryButton(
                                "Add entry",
                                onClick = {
                                    localError = ""
                                    val name = label.trim()
                                    if (name.isEmpty()) { localError = "Enter a name."; return@PrimaryButton }
                                    val data = LinkedHashMap<String, String>()
                                    when (tab) {
                                        "Timetable" -> {
                                            if (!Regex("\\d{2}:\\d{2}").matches(startTime) || !Regex("\\d{2}:\\d{2}").matches(endTime)) { localError = "Enter times as HH:MM."; return@PrimaryButton }
                                            if (startTime >= endTime) { localError = "The end time must be after the start."; return@PrimaryButton }
                                            data["day"] = day
                                            data["time"] = startTime
                                            data["end"] = endTime
                                            data["room"] = room.trim()
                                        }
                                        "Tasks" -> {
                                            if (dueDate.isEmpty()) { localError = "Choose a due date."; return@PrimaryButton }
                                            data["date"] = dueDate
                                            data["type"] = taskType
                                        }
                                        "Attendance" -> {
                                            val a = attended.toIntOrNull() ?: 0
                                            val n = totalClasses.toIntOrNull() ?: 0
                                            val t = target.toIntOrNull() ?: 75
                                            if (a > n) { localError = "Attended classes cannot exceed the total."; return@PrimaryButton }
                                            if (t !in 1..100) { localError = "Target must be between 1 and 100."; return@PrimaryButton }
                                            data["attended"] = a.toString()
                                            data["total"] = n.toString()
                                            data["target"] = t.toString()
                                        }
                                        "Grades" -> {
                                            val c = credits.toDoubleOrNull()
                                            val p = points.toDoubleOrNull()
                                            if (c == null || c <= 0.0 || p == null || p < 0.0 || p > 10.0) { localError = "Enter valid credits and grade points (0–10)."; return@PrimaryButton }
                                            data["credits"] = credits
                                            data["points"] = points
                                            data["term"] = term
                                        }
                                    }
                                    vm.saveEntry(Entry(UUID.randomUUID().toString(), name, tab, data)) {
                                        label = ""
                                        if (tab == "Timetable") { startTime = ""; endTime = ""; room = "" }
                                        if (tab == "Tasks") dueDate = ""
                                        if (tab == "Attendance") { attended = "0"; totalClasses = "0" }
                                        if (tab == "Grades") { credits = ""; points = "" }
                                    }
                                },
                                enabled = !vm.busy,
                            )
                        }
                    }
                }
            }

            items(mine, key = { it.id }) { r ->
                val d = r.data
                Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.label, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val sub = when (tab) {
                                    "Timetable" -> "${dayNames.getOrNull(d["day"]?.toIntOrNull() ?: -1) ?: ""} · ${d["time"]} – ${d["end"]} · ${d["room"] ?: ""}"
                                    "Attendance" -> "${d["attended"]}/${d["total"]} · Target ${d["target"]}% · ${attendanceText(d["attended"]?.toIntOrNull() ?: 0, d["total"]?.toIntOrNull() ?: 0, d["target"]?.toIntOrNull() ?: 75)}"
                                    "Grades" -> "S${d["term"]} · ${d["credits"]} credits · ${d["points"]} points"
                                    "Tasks" -> "${d["type"]} · ${d["date"]}${if (d["done"] == "yes") " · Done ✓" else ""}"
                                    "Stars" -> d["text"] ?: ""
                                    else -> ""
                                }
                                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { deleteTarget = r }) { Icon(Icons.Default.Delete, "Delete ${r.label}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            when (tab) {
                                "Attendance" -> {
                                    SoftButton("Present", onClick = {
                                        vm.saveEntry(
                                            r.copy(
                                                data = d + mapOf(
                                                    "attended" to ((d["attended"]?.toIntOrNull() ?: 0) + 1).toString(),
                                                    "total" to ((d["total"]?.toIntOrNull() ?: 0) + 1).toString(),
                                                )
                                            )
                                        )
                                    }, enabled = !vm.busy)
                                    SoftButton("Absent", onClick = {
                                        vm.saveEntry(
                                            r.copy(
                                                data = d + mapOf(
                                                    "total" to ((d["total"]?.toIntOrNull() ?: 0) + 1).toString(),
                                                )
                                            )
                                        )
                                    }, enabled = !vm.busy)
                                }
                                "Tasks" -> SoftButton(
                                    if (d["done"] == "yes") "Completed ✓" else "Mark done",
                                    onClick = { vm.saveEntry(r.copy(data = d + ("done" to if (d["done"] == "yes") "" else "yes"))) },
                                    enabled = !vm.busy,
                                )
                                "Searches" -> SoftButton("Search", onClick = {
                                    switchTab("")
                                    q = r.label
                                })
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    deleteTarget?.let { r ->
        ConfirmDialog(
            title = "Remove this entry?",
            text = r.label,
            confirm = "Remove",
            danger = true,
            onConfirm = { vm.saveEntry(r, del = true) },
            onDismiss = { deleteTarget = null },
        )
    }
}
