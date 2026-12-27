package com.cambuzz.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cambuzz.app.AppViewModel
import com.cambuzz.app.Route
import com.cambuzz.app.data.Person
import com.cambuzz.app.data.Post
import com.cambuzz.app.data.formatDate
import com.cambuzz.app.data.formatDateTime
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val portfolioFields = listOf("skills", "languages", "projects", "achievements", "certifications", "volunteering", "availability")
private val networkFields = listOf(
    "instagram" to "Instagram",
    "twitter" to "X (Twitter)",
    "github" to "GitHub",
    "discord" to "Discord",
    "linkedin" to "LinkedIn",
    "portfolio" to "Portfolio",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(vm: AppViewModel, id: String) {
    val state = vm.state ?: return
    val person = state.person(id)
    if (person == null) {
        EmptyState("This student is not available.")
        return
    }
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    val mine = id == state.me
    var preview by remember(id) { mutableStateOf(false) }
    val own = mine && !preview
    var tab by remember(id) { mutableStateOf("Posts") }
    var reportOpen by remember { mutableStateOf(false) }
    var showQr by remember(id) { mutableStateOf(false) }
    val tabs = listOf("Posts", "Listings", "Clubs") + if (own) listOf("My events") else emptyList()
    val posts = state.posts.filter { !it.privateGroup }
    val tabPosts: List<Post> = when (tab) {
        "My events" -> posts.filter { it.kind == "Events" && it.finishTime() > now && (vm.hasMark(it.id, "going") || it.owner == id) }
            .sortedWith(compareBy<Post> { it.eventStatus(now) == "Cancelled" }.thenBy { it.start })
        "Clubs" -> posts.filter { it.kind == "Clubs" && (it.owner == id || state.marks.any { m -> m.post == it.id && m.kind == "join" && m.uid == id }) }
        "Listings" -> posts.filter { it.owner == id && it.kind == "Market" }
        else -> posts.filter { it.owner == id && (it.kind == "Hive" || it.kind == "Events") }
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            // Profile banner: rounded yellow card with the college name and bee, then the identity block overlapping it.
            Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 10.dp).height(206.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(26.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFFFE88A), Color(0xFFFFD549)))),
                ) {
                    Box(Modifier.size(150.dp).align(Alignment.TopEnd).offset(x = 48.dp, y = (-56).dp).clip(CircleShape).background(Color.White.copy(alpha = 0.20f)))
                    Box(Modifier.size(92.dp).align(Alignment.BottomStart).offset(x = (-30).dp, y = 40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)))
                    Row(
                        Modifier.fillMaxWidth().height(150.dp).padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.78f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.School, null, Modifier.size(20.dp), tint = Ink)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    "CAMPUS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                                    color = Ink.copy(alpha = 0.55f),
                                )
                                Text(
                                    state.hive,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 20.sp),
                                    color = Ink,
                                )
                            }
                        }
                        BeeImage(Modifier.width(146.dp).height(126.dp), floatMillis = 4000)
                    }
                }
                Row(
                    Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 10.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                        ProfileAvatar(person, 78.dp, Modifier.padding(3.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f).padding(bottom = 4.dp)) {
                        Text(
                            person.name,
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp),
                            maxLines = 2,
                        )
                        if (!person.username.isNullOrEmpty()) Text("@${person.username}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.height(2.dp))
                        when {
                            person.alumniYear != null -> MedalBadge("Alumni · Class of ${person.alumniYear}")
                            person.official -> Text("Official account", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            person.studentVerified -> MedalBadge("Verified student")
                            else -> Text("Student", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val course = person.details["course"]
                        if (!course.isNullOrEmpty()) Text(course, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(12.dp))
                val bio = person.details["bio"]
                if (!bio.isNullOrEmpty()) Text(bio, style = MaterialTheme.typography.bodyLarge)
                val interests = person.details["interests"]?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
                if (interests.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        interests.forEach { i -> Chip(i, false, onClick = {}) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                portfolioFields.forEach { field ->
                    val value = person.details[field]
                    if (!value.isNullOrEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(field.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                val profileLink = "https://sturent-beta.vercel.app/#/Profile/$id"
                val qr = remember(id, showQr) { if (showQr) QrCode.encode(profileLink) else null }
                SoftButton(
                    if (showQr) "Hide QR code" else "Share profile QR",
                    onClick = {
                        if (!showQr && QrCode.encode(profileLink) == null) shareProfile(context, person.name, id) else showQr = !showQr
                    },
                )
                if (showQr && qr != null) {
                    Spacer(Modifier.height(12.dp))
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(shape = RoundedCornerShape(18.dp), color = Color.White, shadowElevation = 3.dp) {
                            QrView(qr, Modifier.padding(14.dp).size(196.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Only members of this college can open your profile.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
                // College details as tiles, like the web ProfileInfo cards.
                val dept = person.details["department"]
                val year = person.details["year"]
                val semester = person.details["semester"]
                val roll = if (own) state.privateFields["roll"] else null
                if (!dept.isNullOrEmpty() || (!year.isNullOrEmpty() && !semester.isNullOrEmpty()) || !roll.isNullOrEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!dept.isNullOrEmpty()) InfoTile(Icons.Default.School, "Department", dept, Modifier.weight(1f), highlight = true)
                        if (!year.isNullOrEmpty() && !semester.isNullOrEmpty()) {
                            InfoTile(Icons.Default.CalendarMonth, "Year", "Year $year", Modifier.weight(1f))
                            InfoTile(Icons.Default.CalendarMonth, "Semester", "Semester $semester", Modifier.weight(1f))
                        }
                    }
                    if (!roll.isNullOrEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        InfoTile(Icons.Default.Lock, "Roll number · Only me", roll, Modifier.fillMaxWidth())
                    }
                }
                // Profile links as labelled chips, like the web ProfileInfo links.
                val links = networkFields.mapNotNull { (key, label) ->
                    val url = profileUrl(key, person.details[key])
                    if (url == null) null else Triple(key, label, url)
                }
                if (links.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        links.forEach { (_, label, url) ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { openUrl(context, url) },
                            ) {
                                Text(label, Modifier.padding(horizontal = 12.dp, vertical = 10.dp), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                if (own && semester.isNullOrEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable { vm.go(Route.EditProfile) }.padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.School, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Add your year and semester in Edit profile to enable automatic term updates.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                if (own) {
                    val progress = listOf(
                        person.name.isNotEmpty(),
                        !person.avatar.isNullOrEmpty(),
                        !dept.isNullOrEmpty(),
                        !semester.isNullOrEmpty(),
                        !(person.details["bio"] ?: state.privateFields["bio"]).isNullOrEmpty(),
                    ).count { it } * 20
                    if (progress < 100) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth().clickable { vm.go(Route.EditProfile) }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Profile completion · $progress%", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(14.dp))
                            Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.outlineVariant)) {
                                Box(Modifier.fillMaxWidth(progress / 100f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.tertiary))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (mine) {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (preview) {
                            ProfileActionButton("Exit classmate preview", primary = false, onClick = { preview = false }, modifier = Modifier.fillMaxWidth())
                        } else {
                            if (vm.canManage) ProfileActionButton("Main admin", primary = true, icon = Icons.Default.Shield, onClick = { vm.go(Route.Platform) }, modifier = Modifier.fillMaxWidth())
                            if (state.admin) ProfileActionButton("Campus admin", primary = false, icon = Icons.Default.Settings, onClick = { vm.go(Route.Admin) })
                            ProfileActionButton("Edit profile", primary = true, icon = Icons.Default.Edit, onClick = { vm.go(Route.EditProfile) })
                            ProfileActionButton("Saved posts", primary = false, icon = Icons.Default.BookmarkBorder, onClick = { vm.tab("Saved") })
                            ProfileActionButton("View as classmate", primary = false, icon = Icons.Default.Visibility, onClick = { preview = true; tab = "Posts" })
                            ProfileActionButton("Settings", primary = false, icon = Icons.Default.Settings, onClick = { vm.go(Route.Settings) })
                        }
                    }
                } else {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ProfileActionButton("Message", primary = true, icon = Icons.Default.Message, onClick = { vm.openChat(peer = id) })
                        val blocked = vm.ownActivity("block", id) != null
                        ProfileActionButton(if (blocked) "Unblock" else "Block", primary = false, icon = Icons.Default.Block, onClick = { vm.act("block", id) })
                        ProfileActionButton("Report", primary = false, icon = Icons.Default.Flag, onClick = { reportOpen = true })
                    }
                }
                Spacer(Modifier.height(24.dp))
                // Web .profile-tabs: underlined tabs, full width, yellow active line.
                Column(Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth()) {
                        tabs.forEach { t ->
                            Column(
                                Modifier.weight(1f).clickable { tab = t }.padding(top = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    t,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                    color = if (tab == t) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.height(10.dp))
                                Box(Modifier.fillMaxWidth().height(3.dp).background(if (tab == t) Color(0xFFEDB908) else Color.Transparent))
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                Spacer(Modifier.height(14.dp))
            }
        }
        if (tabPosts.isEmpty()) {
            item { Column(Modifier.padding(horizontal = 16.dp)) { EmptyState("No ${tab.lowercase()} to show.") } }
        } else {
            items(tabPosts, key = { "profile-" + it.id }) { p ->
                Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                    ClickableCard(onClick = { vm.openPost(p) }) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            CoverImage(p.image, p.pic, Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.title, style = MaterialTheme.typography.titleSmall)
                                val sub = if (p.kind == "Events") "${p.eventStatus(now)} · ${formatDate(p.start)} · ${shortTime(p.start)}" else p.tag
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        if (own) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    SoftButton(
                        when (tab) {
                            "Listings" -> "List an item"
                            "Posts" -> "Share an update"
                            "Clubs" -> "Explore clubs"
                            else -> "Explore events"
                        },
                        onClick = {
                            when (tab) {
                                "Listings" -> vm.compose("Market")
                                "Posts" -> vm.compose("Hive")
                                "Clubs" -> vm.tab("Clubs")
                                else -> vm.tab("Events")
                            }
                        },
                    )
                }
            }
            item {
                // Divider, then a red Sign out pill button on the right.
                Column(Modifier.padding(horizontal = 16.dp).padding(top = 24.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                        ProfileActionButton("Sign out", primary = false, danger = true, icon = Icons.Default.Logout, onClick = { vm.logoutNow() })
                    }
                }
            }
        }
    }

    if (reportOpen) {
        ReportDialog(
            onSubmit = { reason -> if (reason.isNotBlank()) vm.act("report", id, null, reason.trim()) },
            onDismiss = { reportOpen = false },
        )
    }
}

@Composable
private fun ProfileAvatar(person: Person, size: Dp, modifier: Modifier = Modifier) {
    if (!person.avatar.isNullOrEmpty()) {
        AsyncImage(model = person.avatar, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier.size(size).clip(CircleShape))
    } else {
        val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        Box(modifier.size(size).clip(CircleShape).background(if (dark) Color(0xFF3B2F52) else Color(0xFFE7DCFF)), contentAlignment = Alignment.Center) {
            Text(
                person.name.firstOrNull()?.uppercase() ?: "?",
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                color = if (dark) Color(0xFFD8C2FF) else Ink,
            )
        }
    }
}

@Composable
private fun ProfileActionButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    // Web .profile-actions button on mobile: 13sp bold, 10dp padding, with an icon.
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 44.dp),
        shape = RoundedCornerShape(30.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = when {
                danger -> Color(0xFFA3362B)
                primary -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.surfaceVariant
            },
            contentColor = when {
                danger -> Color.White
                primary -> MaterialTheme.colorScheme.surface
                else -> MaterialTheme.colorScheme.onSurface
            },
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
        ),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun shareProfile(context: android.content.Context, name: String, id: String) {
    try {
        val link = "https://sturent-beta.vercel.app/#/Profile/$id"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "$name on CamBuzz")
            putExtra(Intent.EXTRA_TEXT, "$name on CamBuzz\n$link")
        }
        context.startActivity(Intent.createChooser(intent, "Share profile"))
    } catch (_: Exception) {
    }
}

@Composable
private fun InfoTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    val bg = if (highlight) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (highlight) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    val muted = if (highlight) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = modifier,
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(15.dp), tint = muted)
                Spacer(Modifier.width(5.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
            }
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = fg)
        }
    }
}

/** Same link rules as the web profile.ts: accepts handles or URLs and only returns HTTPS links. */
private fun profileUrl(key: String, value: String?): String? {
    var raw = value?.trim().orEmpty()
    if (raw.isEmpty() || raw.length > 256 || raw.any { it.isWhitespace() || it == '\\' }) return null
    val handleDomains = when (key) {
        "instagram" -> "instagram.com"
        "twitter" -> "x.com"
        "github" -> "github.com"
        else -> null
    }
    if (handleDomains != null && Regex("^@?[A-Za-z0-9_.-]+$").matches(raw) && (!raw.contains(".") || raw.startsWith("@"))) {
        raw = handleDomains + "/" + raw.removePrefix("@")
    }
    if (raw.startsWith("http://", ignoreCase = true)) return null
    val withScheme = if (raw.startsWith("https://", ignoreCase = true)) raw else "https://$raw"
    return try {
        val uri = android.net.Uri.parse(withScheme)
        val host = uri.host?.removePrefix("www.") ?: return null
        if (uri.scheme?.lowercase() != "https" || !host.contains(".") || uri.userInfo != null || uri.port != -1) return null
        val domains = when (key) {
            "instagram" -> listOf("instagram.com")
            "twitter" -> listOf("x.com", "twitter.com")
            "github" -> listOf("github.com")
            "discord" -> listOf("discord.com", "discord.gg")
            "linkedin" -> listOf("linkedin.com")
            else -> emptyList()
        }
        if (domains.isNotEmpty() && (host !in domains || uri.path.isNullOrEmpty() || uri.path == "/")) return null
        withScheme
    } catch (_: Exception) {
        null
    }
}

@Composable
fun EditProfileScreen(vm: AppViewModel) {
    val state = vm.state ?: return
    val me = state.person(state.me) ?: return
    val details = me.details
    val private = state.privateFields

    var imageUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var name by remember { mutableStateOf(me.name) }
    var username by remember { mutableStateOf("") }
    var department by remember { mutableStateOf(details["department"] ?: "") }
    var year by remember { mutableStateOf(details["year"] ?: "") }
    var semester by remember { mutableStateOf(details["semester"] ?: "") }
    var roll by remember { mutableStateOf(private["roll"] ?: "") }
    var course by remember { mutableStateOf(private["course"] ?: details["course"] ?: "") }
    var courseVisibility by remember { mutableStateOf(if (private.containsKey("course")) "yes" else "") }
    var bio by remember { mutableStateOf(private["bio"] ?: details["bio"] ?: "") }
    var bioVisibility by remember { mutableStateOf(if (private.containsKey("bio")) "yes" else "") }
    var interests by remember { mutableStateOf(private["interests"] ?: details["interests"] ?: "") }
    var interestsVisibility by remember { mutableStateOf(if (private.containsKey("interests")) "yes" else "") }
    val portfolio = portfolioFields.associateWith { remember { mutableStateOf(details[it] ?: "") } }
    val links = networkFields.associate { (k, _) -> k to remember { mutableStateOf(details[k] ?: "") } }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) imageUri = uri }

    val yearOptions = listOf("" to "Choose year") + (1..4).map { it.toString() to "Year $it" }
    val semesterOptions = listOf("" to "Choose semester") + (1..8).map { it.toString() to "Semester $it" }
    val visibilityOptions = listOf("" to "My college", "yes" to "Only me")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (imageUri != null) {
                AsyncImage(model = imageUri, contentDescription = "Preview", contentScale = ContentScale.Crop, modifier = Modifier.size(72.dp).clip(RoundedCornerShape(36.dp)))
            } else {
                Avatar(me, 72.dp)
            }
            Spacer(Modifier.width(12.dp))
            SoftButton(if (imageUri != null) "Change photo" else "Add profile picture", onClick = { pickImage.launch("image/*") })
        }
        Spacer(Modifier.height(14.dp))
        AppTextField("Display name", name, { name = it }, Modifier.fillMaxWidth(), maxLength = 80)
        if (me.username.isNullOrEmpty()) {
            Spacer(Modifier.height(10.dp))
            AppTextField("Choose a permanent username", username, { username = it }, Modifier.fillMaxWidth(), placeholder = "e.g. anu_24", maxLength = 24)
        }
        Spacer(Modifier.height(16.dp))
        Text("College details", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        AppTextField("Department", department, { department = it }, Modifier.fillMaxWidth(), placeholder = "e.g. Computer Science", maxLength = 100)
        Spacer(Modifier.height(8.dp))
        Text(
            "Department, year and semester are visible to your college. Your roll number stays private. Your year and semester advance on May 31. Only your semester advances on December 1. Updates stop at Year 4, Semester 8.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SelectField("Year", year, yearOptions, { y ->
                year = y
                if (y.isNotEmpty() && semester.isNotEmpty() && (semester.toInt() + 1) / 2 != y.toInt()) semester = ""
            }, Modifier.weight(1f))
            SelectField("Semester", semester, semesterOptions, { semester = it }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        AppTextField("Roll number · Only me", roll, { roll = it }, Modifier.fillMaxWidth(), maxLength = 40)

        Spacer(Modifier.height(16.dp))
        Text("About you", style = MaterialTheme.typography.titleMedium)
        Text("Choose “Only me” for details you want to keep private.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        AppTextField("Course or specialisation", course, { course = it }, Modifier.fillMaxWidth(), maxLength = 200)
        Spacer(Modifier.height(6.dp))
        SelectField("Who can see course", courseVisibility, visibilityOptions, { courseVisibility = it }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        AppTextField("About me", bio, { bio = it }, Modifier.fillMaxWidth(), maxLength = 200)
        Spacer(Modifier.height(6.dp))
        SelectField("Who can see about me", bioVisibility, visibilityOptions, { bioVisibility = it }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        AppTextField("Interests", interests, { interests = it }, Modifier.fillMaxWidth(), placeholder = "music, coding, football", maxLength = 200)
        Spacer(Modifier.height(6.dp))
        SelectField("Who can see interests", interestsVisibility, visibilityOptions, { interestsVisibility = it }, Modifier.fillMaxWidth())

        Spacer(Modifier.height(16.dp))
        Text("Student portfolio", style = MaterialTheme.typography.titleMedium)
        Text("Visible to your college. Share only what you want classmates to see.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        portfolioFields.forEach { field ->
            val st = portfolio.getValue(field)
            AppTextField(field.replaceFirstChar { it.uppercase() }, st.value, { st.value = it }, Modifier.fillMaxWidth().padding(bottom = 8.dp), maxLength = 130)
        }

        Spacer(Modifier.height(8.dp))
        Text("Profile links", style = MaterialTheme.typography.titleMedium)
        Text("Share links with your college. Leave a field blank to hide it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        networkFields.forEach { (key, label) ->
            val st = links.getValue(key)
            AppTextField(label, st.value, { st.value = it }, Modifier.fillMaxWidth().padding(bottom = 8.dp), maxLength = 256)
        }

        if (vm.error != null) {
            Spacer(Modifier.height(6.dp))
            Text(vm.error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(8.dp))
        PrimaryButton(
            if (vm.busy) "Saving…" else "Save profile",
            onClick = {
                val fields = LinkedHashMap<String, String>()
                fields["name"] = name.trim()
                fields["department"] = department.trim()
                if (year.isNotEmpty() && semester.isNotEmpty()) {
                    if ((semester.toInt() + 1) / 2 != year.toInt()) {
                        vm.notice = "Choose a year and a matching semester."
                        return@PrimaryButton
                    }
                    fields["year"] = year
                    fields["semester"] = semester
                }
                fields["roll"] = roll.trim()
                fields["course"] = course.trim()
                fields["bio"] = bio.trim()
                fields["interests"] = interests.trim()
                if (courseVisibility == "yes") fields["coursePrivate"] = "yes"
                if (bioVisibility == "yes") fields["bioPrivate"] = "yes"
                if (interestsVisibility == "yes") fields["interestsPrivate"] = "yes"
                portfolioFields.forEach { field -> fields[field] = portfolio.getValue(field).value.trim() }
                networkFields.forEach { (key, _) -> fields[key] = links.getValue(key).value.trim() }
                vm.launchApp {
                    vm.saveProfile(fields, if (me.username.isNullOrEmpty()) username.trim() else null, imageUri) { vm.back() }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            loading = vm.busy,
        )
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val state = vm.state ?: return
    val context = LocalContext.current
    var showDelete by remember { mutableStateOf(false) }
    val me = state.person(state.me)
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> vm.onNotificationPermission(granted) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Signed in as ${vm.api.email ?: "your account"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        SelectField("Appearance", vm.theme, listOf("System" to "System", "Light" to "Light", "Dark" to "Dark"), { vm.changeTheme(it) }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        // Same switches as the web Settings page.
        PrefToggle("Send with Enter", vm.sendEnter) { vm.togglePref("sendEnter") }
        PrefToggle("Show message previews", vm.previews) { vm.togglePref("previews") }
        PrefToggle("Show notification dots", vm.badges) { vm.togglePref("badges") }
        PrefToggle("Compact conversation list", vm.compactInbox) { vm.togglePref("compact") }
        PrefToggle("Campus feed alerts", vm.campusAlerts) { vm.togglePref("campusAlerts") }
        PrefToggle("Club and group alerts", vm.clubAlerts) { vm.togglePref("clubAlerts") }
        PrefToggle("Marketplace alerts", vm.marketAlerts) { vm.togglePref("marketAlerts") }
        Spacer(Modifier.height(10.dp))
        SoftButton(
            if (vm.notificationsOn) "Message notifications: On" else "Message notifications: Off",
            onClick = {
                if (vm.notificationsOn) {
                    vm.setNotificationsEnabled(false)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    vm.setNotificationsEnabled(true)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "Get phone alerts for messages, posts, clubs, events and requests, even when the app is closed.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
        )
        Spacer(Modifier.height(6.dp))
        SelectField(
            "Event reminder time",
            vm.lead.toString(),
            listOf("10" to "10 minutes before", "30" to "30 minutes before", "60" to "1 hour before", "1440" to "1 day before"),
            { vm.changeLead(it.toInt()) },
            Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        Text("On this device", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        SoftButton("Export profile, planner and posts", onClick = {
            try {
                val data = JSONObject()
                val profile = JSONObject()
                profile.put("name", me?.name ?: "")
                profile.put("details", JSONObject(me?.details ?: emptyMap<String, String>()))
                data.put("profile", profile)
                val planner = JSONArray()
                vm.entries.forEach { e -> planner.put(JSONObject().put("id", e.id).put("section", e.section).put("label", e.label).put("data", JSONObject(e.data))) }
                data.put("planner", planner)
                val myPosts = JSONArray()
                state.posts.filter { it.owner == state.me }.forEach { p ->
                    myPosts.put(JSONObject().put("id", p.id).put("kind", p.kind).put("title", p.title).put("body", p.body).put("tag", p.tag))
                }
                data.put("posts", myPosts)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_SUBJECT, "My CamBuzz data")
                    putExtra(Intent.EXTRA_TEXT, data.toString(2))
                }
                context.startActivity(Intent.createChooser(intent, "Export CamBuzz data"))
            } catch (_: Exception) {
                vm.notice = "Could not export data."
            }
        }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        SoftButton("Sign out other devices", onClick = { vm.signOutOtherDevices() }, modifier = Modifier.fillMaxWidth(), enabled = !vm.busy)
        if (vm.feedback.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(vm.feedback, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        }
        Spacer(Modifier.height(16.dp))
        Text("Privacy and account", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        SoftButton("Change password", onClick = { vm.go(Route.ChangePassword) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        SoftButton("Delete account", onClick = { showDelete = true }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        Text("Muted conversations", style = MaterialTheme.typography.titleMedium)
        val muted = state.activity.filter { it.kind == "mute" }
        if (muted.isEmpty()) EmptyState("No muted conversations")
        muted.forEach { a ->
            SoftButton(
                "Unmute " + (a.target?.let { state.name(it) } ?: state.posts.firstOrNull { it.id == a.post }?.title ?: "conversation"),
                onClick = { vm.act("mute", a.target, a.post) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
            )
        }
        Text("Blocked students cannot send you direct messages.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        state.activity.filter { it.kind == "block" }.forEach { a ->
            SoftButton("Unblock ${state.name(a.target)}", onClick = { vm.act("block", a.target) }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp))
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton("Sign out", onClick = { vm.logoutNow() }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(30.dp))
    }
    if (showDelete) {
        DeleteAccountDialog(
            onConfirm = { showDelete = false; vm.deleteAccount { } },
            onDismiss = { showDelete = false },
        )
    }
}

@Composable
private fun PrefToggle(label: String, checked: Boolean, onChange: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onChange() }.padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = { onChange() })
    }
}

@Composable
private fun DeleteAccountDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete account") },
        text = {
            Column {
                Text("Permanently delete your account, posts, clubs and messages? Type DELETE to confirm.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                AppTextField("Type DELETE", text, { text = it }, Modifier.fillMaxWidth(), maxLength = 10)
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = text.trim() == "DELETE") { Text("Delete account", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ChangePasswordScreen(vm: AppViewModel) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        AppTextField("New password (12+ characters)", password, { password = it }, Modifier.fillMaxWidth(), password = true, maxLength = 72)
        Spacer(Modifier.height(10.dp))
        AppTextField("Confirm new password", confirm, { confirm = it }, Modifier.fillMaxWidth(), password = true, maxLength = 72)
        Spacer(Modifier.height(14.dp))
        PrimaryButton("Save password", onClick = {
            if (password.length < 12) { vm.notice = "Choose a password with at least 12 characters."; return@PrimaryButton }
            if (password != confirm) { vm.notice = "Passwords do not match. Please try again."; return@PrimaryButton }
            vm.launchApp {
                vm.changePassword(password) {
                    vm.notice = "Password updated."
                    vm.back()
                }
            }
        }, modifier = Modifier.fillMaxWidth(), loading = vm.busy)
        if (vm.error != null) {
            Spacer(Modifier.height(8.dp))
            Text(vm.error ?: "", color = MaterialTheme.colorScheme.error)
        }
    }
}

private data class AlertRow(val key: String, val time: Long, val text: String, val post: Post?, val kind: String)

@Composable
fun AlertsScreen(vm: AppViewModel) {
    val state = vm.state ?: return
    val me = state.me
    val posts = state.posts.filter { !it.privateGroup }
    val postsById = posts.associateBy { it.id }
    val rooms = state.posts.filter { it.kind == "Clubs" }
    val myPosts = posts.filter { it.owner == me }
    var view by remember { mutableStateOf("All") }
    val alerts = buildList {
        posts.filter { it.kind == "Events" && it.iv("status") == "Cancelled" && vm.hasMark(it.id, "going") }.forEach { p ->
            val t = com.cambuzz.app.data.parseIso(p.iv("cancelledAt")).takeIf { it > 0 } ?: p.created
            add(AlertRow((p.id) + "-" + t, t, "Cancelled · ${p.title}", p, "Events"))
        }
        state.requests.forEach { r ->
            val p = postsById[r.postId]
            if (p != null) {
                val t = com.cambuzz.app.data.parseIso(r.updatedAt ?: r.createdAt)
                val who = if (r.requesterId == me) "Your request" else state.name(r.requesterId) + "’s request"
                val detail = if (r.rating != null) "rated ${r.rating}/5" else if (r.completedAt != null) "completed" else r.status
                add(AlertRow(p.id + "-" + t + "-" + r.id, t, "$who · $detail", p, "Market"))
            }
        }
        val latestClub = LinkedHashMap<String, com.cambuzz.app.data.Message>()
        state.messages.filter { it.club != null && it.sender != me }.forEach { m -> latestClub[m.club ?: ""] = m }
        latestClub.values.filter { m -> vm.ownActivity("mute", null, m.club) == null }.forEach { m ->
            val p = rooms.firstOrNull { it.id == m.club }
            if (p != null) add(AlertRow((p.id) + "-" + m.time, m.time, state.name(m.sender) + " · " + (m.announcement ?: m.body.take(80)), p, "Clubs"))
        }
        posts.filter { it.owner != me }.forEach { p ->
            add(AlertRow(p.id + "-" + p.created, p.created, p.title, p, p.kind))
        }
        state.activity.filter { it.kind == "comment" && it.actor != me }.forEach { a ->
            val p = myPosts.firstOrNull { it.id == a.post }
            if (p != null) add(AlertRow(p.id + "-" + com.cambuzz.app.data.parseIso(a.createdAt), com.cambuzz.app.data.parseIso(a.createdAt), state.name(a.actor) + " commented · " + a.body, p, p.kind))
        }
        state.marks.filter { m -> m.uid != me && m.kind in listOf("going", "join", "pending") }.forEach { m ->
            val p = myPosts.firstOrNull { it.id == m.post }
            if (p != null) {
                val verb = when (m.kind) {
                    "going" -> " RSVP’d"
                    "join" -> " joined"
                    else -> " requested access"
                }
                add(AlertRow(p.id + "-" + (m.time ?: 0), m.time ?: 0, state.name(m.uid) + verb, p, p.kind))
            }
        }
        val now = System.currentTimeMillis()
        posts.filter { it.kind == "Events" && it.iv("status") != "Cancelled" && vm.ownActivity("reminder", null, it.id) != null }
            .filter { it.start - now <= vm.lead * 60000L && it.start > now - 3600000L }
            .forEach { p ->
                val t = p.start - vm.lead * 60000L
                add(AlertRow(p.id + "-" + t, t, "Starting soon · ${p.title}", p, "Events"))
            }
    }.filter { view == "All" || it.kind == view }.sortedByDescending { it.time }

    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Notifications", style = MaterialTheme.typography.headlineMedium)
                SoftButton("Mark all as read", onClick = { vm.markAllSeen() })
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Market", "Clubs", "Events", "Hive").forEach { t -> Chip(t, view == t, onClick = { view = t }) }
            }
        }
        if (alerts.isEmpty()) item { EmptyState("You’re caught up.") }
        items(alerts, key = { it.key }) { a ->
            val unread = a.time > state.seen && a.key !in vm.readAlerts
            ClickableCard(onClick = {
                vm.markAlertRead(a.key)
                a.post?.let { vm.openPost(it) }
            }) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (unread) {
                        Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.primary) { Box(Modifier.size(8.dp)) }
                        Spacer(Modifier.width(8.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(a.text, style = MaterialTheme.typography.bodyMedium)
                        Text("${a.post?.title ?: ""} · ${formatDateTime(a.time)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}
