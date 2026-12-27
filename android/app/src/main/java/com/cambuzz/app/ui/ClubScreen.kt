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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cambuzz.app.AppViewModel
import com.cambuzz.app.data.Message
import com.cambuzz.app.data.formatDate
import com.cambuzz.app.data.formatDateTime
import com.cambuzz.app.data.parseIso

@Composable
fun ClubScreen(vm: AppViewModel, id: String) {
    val state = vm.state ?: return
    val c = state.posts.firstOrNull { it.id == id }
    if (c == null) {
        EmptyState("This club is no longer available.")
        return
    }
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    val joined = vm.joined(c)
    val leads = vm.leads(c)
    val pending = vm.hasMark(c.id, "pending")
    val access = c.iv("access") ?: "Open"
    var headline by remember { mutableStateOf("") }
    var announcementBody by remember { mutableStateOf("") }
    val events = state.posts.filter { it.kind == "Events" && it.iv("organiser") == c.id && it.owner == c.owner }
    val announcements = state.messages.filter { it.club == c.id && !it.announcement.isNullOrEmpty() }
        .sortedWith(compareByDescending<Message> { it.id == c.spotlight }.thenByDescending { it.time })
    val pendingCount = state.marks.count { it.kind == "pending" && it.post == c.id }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box {
            CoverImage(c.image, c.pic, Modifier.fillMaxWidth().height(210.dp))
            Surface(color = androidx.compose.ui.graphics.Color(0xCC1F1E1A), shape = RoundedCornerShape(8.dp), modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                Text("${c.tag} · $access recruitment", color = androidx.compose.ui.graphics.Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            Text(c.title, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(2.dp))
            Text("${c.place} · Led by ${state.name(c.owner)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (joined) {
                    PrimaryButton("Club chat", onClick = { vm.openChat(room = c.id) })
                } else {
                    val disabled = vm.busy || (access == "Closed" && !pending)
                    PrimaryButton(
                        text = when {
                            pending -> "Withdraw request"
                            access == "Closed" -> "Recruitment closed"
                            access == "Approval" -> "Request to join"
                            else -> "Join club"
                        },
                        onClick = { vm.toggleMark(c, "join") },
                        enabled = !disabled,
                    )
                }
                SoftButton(
                    if (leads) "Manage club" + (if (pendingCount > 0) " · $pendingCount pending" else "") else "Club details",
                    onClick = { vm.compose("Clubs", editingId = c.id) },
                    enabled = leads,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text("About the club", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            val meeting = parseIso(c.iv("meeting"))
            if (meeting > now) {
                FactRow(Icons.Default.CalendarMonth, "Next meeting", formatDateTime(meeting))
                Spacer(Modifier.height(8.dp))
            }
            Text(c.body, style = MaterialTheme.typography.bodyLarge)
            val appUrl = c.iv("applicationUrl")?.takeIf { it.startsWith("https://") }
            if (appUrl != null && access != "Closed") TextButton(onClick = { openUrl(context, appUrl) }) { Text("Recruitment form ↗") }
            val resUrl = c.iv("resourcesUrl")?.takeIf { it.startsWith("https://") }
            if (resUrl != null) TextButton(onClick = { openUrl(context, resUrl) }) { Text("Club resources ↗") }

            if (events.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("Upcoming events", style = MaterialTheme.typography.titleMedium)
                events.forEach { event ->
                    ClickableCard(onClick = { vm.openPost(event) }, modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(event.title, style = MaterialTheme.typography.titleSmall)
                                Text(formatDate(event.start), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Leadership", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            val leaders = listOf(c.owner) + state.marks.filter { it.post == c.id && it.role == "leader" }.map { it.uid }.distinct()
            leaders.forEach { uid ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.openProfile(uid) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(state.person(uid), 34.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(state.name(uid), style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (leads) {
                Spacer(Modifier.height(12.dp))
                Text("Members", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                val members = state.marks.filter { it.post == c.id && it.kind == "join" }.map { it.uid }.distinct().filter { it != c.owner }
                if (members.isEmpty()) EmptyState("No members yet.")
                members.forEach { uid ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(state.person(uid), 32.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(state.name(uid), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        val isLeader = state.marks.any { it.post == c.id && it.uid == uid && it.role == "leader" }
                        TextButton(onClick = { vm.manageMember(c.id, uid, if (isLeader) "member" else "leader") }) { Text(if (isLeader) "Remove leader" else "Make leader") }
                        TextButton(onClick = { vm.manageMember(c.id, uid, null) }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Campaign, null, Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Announcements", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(8.dp))
            if (joined) {
                if (leads) {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextField("Announcement headline", headline, { headline = it }, Modifier.fillMaxWidth(), maxLength = 100)
                            AppTextField("Share an update with members…", announcementBody, { announcementBody = it }, Modifier.fillMaxWidth(), singleLine = false, maxLength = 1400)
                            PrimaryButton(
                                "Publish announcement",
                                onClick = {
                                    vm.announce(c.id, headline, announcementBody) {
                                        headline = ""
                                        announcementBody = ""
                                    }
                                },
                                enabled = !vm.busy && headline.trim().isNotEmpty() && announcementBody.trim().isNotEmpty(),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (announcements.isEmpty()) EmptyState("No announcements yet. Updates from club leaders will appear here.")
                announcements.forEach { m ->
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("${state.name(m.sender)} · ${formatDateTime(m.time)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (m.id == c.spotlight) {
                                Spacer(Modifier.height(2.dp))
                                Text("📌 Pinned", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(m.announcement ?: "", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(4.dp))
                            Text(m.body, style = MaterialTheme.typography.bodyMedium)
                            if (leads) {
                                Spacer(Modifier.height(4.dp))
                                TextButton(onClick = { vm.community("spotlight", c.id, if (c.spotlight == m.id) null else m.id) }) {
                                    Text(if (c.spotlight == m.id) "Unpin announcement" else "Pin announcement")
                                }
                            }
                            TextButton(onClick = { vm.openChat(room = c.id) }) { Text("Reply in chat →") }
                        }
                    }
                }
            } else {
                EmptyState(
                    if (pending) "Your request is awaiting approval."
                    else "Join this club to see members’ updates and enter the chat."
                )
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}
