package com.cambuzz.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cambuzz.app.AppViewModel
import com.cambuzz.app.data.MarketRequest
import com.cambuzz.app.data.Post
import com.cambuzz.app.data.formatDate
import com.cambuzz.app.data.formatDateTime
import com.cambuzz.app.data.localDateKey

@Composable
fun FactRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Icon(icon, null, Modifier.padding(8.dp).size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (!subtitle.isNullOrEmpty()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PostDetailScreen(vm: AppViewModel, id: String) {
    val state = vm.state ?: return
    val p = state.posts.firstOrNull { it.id == id }
    if (p == null) {
        EmptyState("This post is no longer available.")
        return
    }
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    val author = state.person(p.owner)
    val me = state.me
    val isMine = p.owner == me
    var reportOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }
    var acceptTarget by remember { mutableStateOf<MarketRequest?>(null) }
    var note by remember { mutableStateOf("") }
    val images = (listOfNotNull(p.image?.takeIf { it.isNotEmpty() }) + p.gallery).distinct()
    val eventEnd = parseIsoOrNull(p.iv("end"))

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (p.kind != "Hive" || images.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().height(220.dp)) {
                if (images.size > 1) {
                    val pager = rememberPagerState(pageCount = { images.size })
                    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                        AsyncImage(model = images[page], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                } else if (images.isNotEmpty()) {
                    AsyncImage(model = images[0], contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    CoverImage(null, p.pic, Modifier.fillMaxSize())
                }
                Surface(color = Color(0xCC1F1E1A), shape = RoundedCornerShape(8.dp), modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                    Text(p.tag.ifEmpty { p.kind }, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                }
                if (p.start > 0) {
                    Surface(color = Color(0xE6FFFFFF), shape = RoundedCornerShape(8.dp), modifier = Modifier.align(Alignment.TopStart).padding(12.dp)) {
                        Text(formatDate(p.start), color = Ink, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { vm.openProfile(p.owner) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(author, 38.dp)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(author?.name ?: "Student", style = MaterialTheme.typography.titleSmall)
                        if (!author?.username.isNullOrEmpty()) {
                            Text("@${author?.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (isMine && !p.privateGroup) {
                    IconButton(onClick = { vm.compose(p.kind, p.iv("board") ?: "", p.id) }) { Icon(Icons.Default.Edit, "Edit details") }
                } else if (!isMine) {
                    IconButton(onClick = { reportOpen = true }) { Icon(Icons.Default.Flag, "Report to campus admin") }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(p.title, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))

            if (p.start > 0 || p.place.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (p.start > 0) {
                        val status = p.eventStatus(now)
                        FactRow(
                            Icons.Default.CalendarMonth,
                            formatDateTime(p.start),
                            status + (if (eventEnd != null) " · Ends ${formatDateTime(eventEnd)}" else ""),
                        )
                    }
                    if (p.place.isNotEmpty()) FactRow(Icons.Default.Place, p.place)
                }
                Spacer(Modifier.height(12.dp))
            }

            Text(p.body, style = MaterialTheme.typography.bodyLarge)

            // ---------- Events ----------
            if (p.kind == "Events") {
                Spacer(Modifier.height(14.dp))
                val status = p.eventStatus(now)
                if (status != "Cancelled") {
                    val going = vm.hasMark(p.id, "going")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (going) SoftButton("Cancel RSVP", onClick = { vm.toggleMark(p, "going") })
                        else PrimaryButton("RSVP", onClick = { vm.toggleMark(p, "going") })
                        val reminding = vm.ownActivity("reminder", null, p.id) != null
                        SoftButton(if (reminding) "Remove reminder" else "Remind me", onClick = { vm.act("reminder", null, p.id) }, selected = reminding)
                    }
                    if (going) {
                        Spacer(Modifier.height(10.dp))
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                Text("RSVP pass", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(p.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("${author?.name ?: "Student"} · ${formatDateTime(p.start)}${if (eventEnd != null) " · Ends ${formatDateTime(eventEnd)}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Spacer(Modifier.height(4.dp))
                                Text("Show this pass at check-in.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                    val appUrl = p.iv("applicationUrl")?.takeIf { it.startsWith("https://") }
                    if (appUrl != null && p.finishTime() > now) {
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { openUrl(context, appUrl) }) { Text("External registration ↗") }
                        Text("RSVP separately in CamBuzz.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val mapUrl = p.iv("mapUrl")?.takeIf { it.startsWith("https://") }
                    if (mapUrl != null) TextButton(onClick = { openUrl(context, mapUrl) }) { Text("Open venue map ↗") }
                } else {
                    Text("This event was cancelled.", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    if (vm.hasMark(p.id, "going")) SoftButton("Cancel RSVP", onClick = { vm.toggleMark(p, "going") })
                }
            }

            // ---------- Hive boards ----------
            val board = p.iv("board")
            if (p.kind == "Hive" && !board.isNullOrEmpty()) {
                Spacer(Modifier.height(14.dp))
                val closed = p.iv("closed") == "true" || ((p.iv("due") ?: "9999") < localDateKey(now))
                Text("$board ${if (closed) "· Closed" else ""}", style = MaterialTheme.typography.titleMedium)
                val line = listOfNotNull(p.iv("reportType"), p.iv("location"), p.iv("subject"), p.iv("skills"), p.iv("due")).joinToString(" · ")
                if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val resource = p.iv("resource")?.takeIf { it.startsWith("https://") }
                if (resource != null) TextButton(onClick = { openUrl(context, resource) }) { Text("Open external resource ↗") }
                Spacer(Modifier.height(8.dp))
                if (board == "Polls") {
                    PollSection(vm, p)
                } else if (!closed && !isMine) {
                    SoftButton(
                        when (board) {
                            "Find a team" -> "Apply by message"
                            "Lost & Found" -> "Contact privately"
                            else -> "Enquire privately"
                        },
                        onClick = { vm.openChat(peer = p.owner) },
                    )
                }
            }

            // ---------- Marketplace ----------
            if (p.kind == "Market") {
                Spacer(Modifier.height(14.dp))
                val requests = state.requests.filter { it.postId == p.id }
                val myRequest = requests.firstOrNull { it.requesterId == me && it.status != "cancelled" }
                val available = (p.iv("status") ?: "Available") == "Available"
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(
                            if (!p.iv("price").isNullOrEmpty()) "₹${p.iv("price")}" else "Contact for terms",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                        Text(
                            listOfNotNull(p.iv("listingType") ?: "Selling", p.iv("condition"), p.iv("status") ?: "Available").joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text("Seller · ${author?.name ?: "Student"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (!isMine && available && myRequest == null) {
                    AppTextField(
                        if (p.iv("listingType") == "Wanted") "Your offer or note" else "Offer amount, rental dates or a note",
                        note,
                        { note = it },
                        Modifier.fillMaxWidth(),
                        singleLine = false,
                        maxLength = 400,
                    )
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton(
                        if (p.iv("listingType") == "Wanted") "Offer help" else "Request item",
                        onClick = {
                            vm.requestListing(p, note)
                            note = ""
                        },
                    )
                }
                if (isMine) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton("Edit listing", onClick = { vm.compose("Market", editingId = p.id) })
                        SoftButton("Delete listing", onClick = { deleteOpen = true })
                    }
                }
                if (requests.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text(if (isMine) "Requests on this listing" else "Your request", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        requests.forEach { r ->
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    val who = if (r.requesterId == me) "Your request" else state.name(r.requesterId)
                                    val stateText = when {
                                        r.completedAt != null -> "completed"
                                        else -> r.status
                                    }
                                    Text("$who · $stateText", style = MaterialTheme.typography.titleSmall)
                                    if (r.note.isNotEmpty()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(r.note, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (r.rating != null) {
                                        Spacer(Modifier.height(2.dp))
                                        Text("Rated ${r.rating}/5", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (isMine && r.status == "pending") {
                                            SoftButton("Message", onClick = { vm.openChat(peer = r.requesterId) })
                                            SoftButton("Accept", onClick = { acceptTarget = r })
                                            SoftButton("Decline", onClick = { vm.decideRequest(p.id, r.id, "declined") })
                                        }
                                        if (r.requesterId == me && r.status == "pending") {
                                            SoftButton("Cancel request", onClick = { vm.decideRequest(p.id, r.id, "cancelled") })
                                        }
                                        if ((isMine || r.requesterId == me) && r.status == "accepted" && r.completedAt == null) {
                                            SoftButton("Mark complete", onClick = { vm.community("complete", p.id, r.id) })
                                        }
                                        if (!isMine && r.requesterId == me) {
                                            SoftButton("Message seller", onClick = { vm.openChat(peer = p.owner) })
                                        }
                                    }
                                    if (r.completedAt != null && r.requesterId == me && r.rating == null) {
                                        Spacer(Modifier.height(4.dp))
                                        Text("Rate this exchange", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Row {
                                            (1..5).forEach { n ->
                                                TextButton(onClick = { vm.community("rate", p.id, r.id, n) }) { Text("$n ★") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Save and like row
            if (p.kind == "Hive") {
                Spacer(Modifier.height(14.dp))
                val liked = vm.hasMark(p.id, "like")
                val likeCount = state.marks.count { it.post == p.id && it.kind == "like" }
                val saved = vm.hasMark(p.id, "save")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftButton((if (liked) "♥ " else "♡ ") + "$likeCount", onClick = { vm.toggleMark(p, "like") }, selected = liked)
                    SoftButton(if (saved) "Saved" else "Save for later", onClick = { vm.toggleMark(p, "save") }, selected = saved)
                }
            } else {
                Spacer(Modifier.height(14.dp))
                val saved = vm.hasMark(p.id, "save")
                SoftButton(if (saved) "Saved" else "Save for later", onClick = { vm.toggleMark(p, "save") }, selected = saved)
            }
            Spacer(Modifier.height(36.dp))
        }
    }

    if (reportOpen) {
        ReportDialog(
            onSubmit = { reason -> if (reason.isNotBlank()) vm.act("report", null, p.id, reason.trim()) },
            onDismiss = { reportOpen = false },
        )
    }
    if (deleteOpen) {
        ConfirmDialog(
            title = "Delete this post?",
            text = "Delete this post and any associated club chat?",
            confirm = "Delete",
            danger = true,
            onConfirm = {
                vm.deletePost(p) {
                    if (!vm.back()) vm.tab(if (p.kind == "Market") "Market" else "Hive")
                }
            },
            onDismiss = { deleteOpen = false },
        )
    }
    acceptTarget?.let { r ->
        ConfirmDialog(
            title = "Reserve this listing?",
            text = "Reserve this listing for ${state.name(r.requesterId)} and decline all other pending requests?",
            confirm = "Accept",
            onConfirm = { vm.decideRequest(p.id, r.id, "accepted") },
            onDismiss = { acceptTarget = null },
        )
    }
}

private fun parseIsoOrNull(value: String?): Long? {
    val parsed = com.cambuzz.app.data.parseIso(value)
    return if (parsed > 0) parsed else null
}

@Composable
fun PollSection(vm: AppViewModel, post: Post) {
    val me = vm.state?.me ?: return
    val votes = vm.pollVotes[post.id] ?: emptyList()
    val own = votes.firstOrNull { it.student == me }
    LaunchedEffect(post.id) { vm.loadPoll(post.id) }
    val options = (post.iv("options") ?: "").split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    val closed = post.iv("closed") == "true" || ((post.iv("due") ?: "9999") < localDateKey(System.currentTimeMillis()))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Campus poll · ${votes.size} votes", style = MaterialTheme.typography.titleSmall)
        options.forEach { option ->
            val count = votes.count { it.choice == option }
            SoftButton(
                text = option + (if (own?.choice == option) " ✓ Undo" else "") + "  ($count)",
                onClick = { vm.votePoll(post.id, option) },
                enabled = !vm.busy && !closed && (own == null || own.choice == option),
                selected = own?.choice == option,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text("Votes are visible to campus members.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { vm.loadPoll(post.id) }) { Text("Refresh votes") }
    }
}
