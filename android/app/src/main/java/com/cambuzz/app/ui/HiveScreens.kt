package com.cambuzz.app.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cambuzz.app.AppViewModel
import com.cambuzz.app.Route
import com.cambuzz.app.data.Post
import com.cambuzz.app.data.formatDate
import com.cambuzz.app.data.formatDateTime
import com.cambuzz.app.data.localDateKey
import com.cambuzz.app.data.parseIso
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun monthShort(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH))

fun dayOfMonth(millis: Long): Int =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).dayOfMonth

@Composable
fun SearchBox(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun PostCard(vm: AppViewModel, post: Post, compact: Boolean = false) {
    val state = vm.state ?: return
    val author = state.person(post.owner)
    val liked = vm.hasMark(post.id, "like")
    val likeCount = state.marks.count { it.post == post.id && it.kind == "like" }
    val saved = vm.hasMark(post.id, "save")
    if (post.kind == "Hive") {
        ClickableCard(onClick = { vm.openPost(post) }) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(author, 38.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(author?.name ?: "Student", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${eventDateLabel(post.created)} · ${post.iv("board")?.let { b -> if (!post.iv("reportType").isNullOrEmpty()) "$b ${post.iv("reportType")}" else b } ?: post.tag}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { vm.toggleMark(post, "save") }) {
                        Icon(
                            if (saved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            if (saved) "Unsave" else "Save",
                            tint = if (saved) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (author?.official == true && post.iv("pinned") == "true") {
                    Spacer(Modifier.height(6.dp))
                    Text("📌 Official announcement", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                }
                Spacer(Modifier.height(8.dp))
                Text(post.title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(post.body, style = MaterialTheme.typography.bodyMedium, maxLines = if (compact) 4 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
                if (!post.image.isNullOrEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    AsyncImage(
                        model = post.image,
                        contentDescription = post.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(14.dp)),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { vm.toggleMark(post, "like") }) {
                        Icon(
                            if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            null,
                            Modifier.size(18.dp),
                            tint = if (liked) if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFFFF8A6B) else Color(0xFFCC4629) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("$likeCount")
                    }
                    TextButton(onClick = { vm.openPost(post) }) { Text("View post") }
                }
            }
        }
    } else {
        ClickableCard(onClick = { vm.openPost(post) }) {
            Column {
                Box {
                    CoverImage(post.image, post.pic, Modifier.fillMaxWidth().height(150.dp))
                    if (post.start > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(10.dp).align(Alignment.TopStart),
                        ) {
                            Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(monthShort(post.start), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${dayOfMonth(post.start)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    IconButton(onClick = { vm.toggleMark(post, "save") }, modifier = Modifier.align(Alignment.TopEnd)) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)) {
                            Icon(
                                if (saved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                if (saved) "Unsave" else "Save",
                                modifier = Modifier.padding(8.dp).size(20.dp),
                                tint = if (saved) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Column(Modifier.padding(12.dp)) {
                    TagPill(post.tag, post.pic)
                    Spacer(Modifier.height(6.dp))
                    Text(post.title, style = MaterialTheme.typography.titleLarge)
                    when (post.kind) {
                        "Market" -> {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (!post.iv("price").isNullOrEmpty()) "₹${post.iv("price")}" else "Contact for terms",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                listOfNotNull(post.iv("condition"), post.iv("status") ?: "Available").joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "${post.iv("listingType") ?: "Selling"} · ${author?.name ?: "Student"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (post.place.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                MetaLine(Icons.Default.Place, post.place)
                            }
                        }
                        "Clubs" -> {
                            Spacer(Modifier.height(4.dp))
                            val member = vm.joined(post)
                            Text(if (member) "Joined" else "${post.iv("access") ?: "Open"} recruitment", style = MaterialTheme.typography.titleSmall)
                            val meetingMillis = parseIso(post.iv("meeting"))
                            if (meetingMillis > System.currentTimeMillis()) {
                                Text("Next · ${formatDateTime(meetingMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(4.dp))
                            val members = vm.clubMembers(post)
                            MetaLine(Icons.Default.Groups, "$members ${if (members == 1) "member" else "members"}")
                            if (post.place.isNotEmpty()) MetaLine(Icons.Default.Place, post.place)
                        }
                        else -> {
                            Spacer(Modifier.height(4.dp))
                            val status = post.eventStatus(System.currentTimeMillis())
                            if (status == "Cancelled") {
                                Text("Cancelled", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                            }
                            MetaLine(Icons.Default.Schedule, "${formatDateTime(post.start)} · $status")
                            if (post.place.isNotEmpty()) MetaLine(Icons.Default.Place, post.place)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetaLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 1.dp)) {
        Icon(icon, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(5.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun HiveHomeScreen(vm: AppViewModel) {
    val state = vm.state ?: return
    val me = state.person(state.me)
    val now = System.currentTimeMillis()
    val posts = state.posts.filter { !it.privateGroup }
    val events = posts.filter { it.kind == "Events" && it.start > now && it.iv("status") != "Cancelled" }.sortedBy { it.start }
    val today = posts.filter { p ->
        p.kind == "Events" && p.finishTime() > now && (p.start <= now || localDateKey(p.start) == localDateKey(now)) && p.eventStatus(now) != "Cancelled"
    }.sortedWith(compareByDescending<Post> { vm.hasMark(it.id, "going") }.thenBy { it.start })
    val feed = posts.filter { it.kind == "Hive" }.sortedByDescending { it.created }.let { list ->
        when (vm.feedTab) {
            "For you" -> list.filter { p ->
                val interests = me?.details?.get("interests")?.lowercase()?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
                p.iv("pinned") == "true" || p.owner == state.me || interests.any { t -> "${p.tag} ${p.title} ${p.body}".lowercase().contains(t) }
            }
            "My department" -> {
                val dept = me?.details?.get("department")
                if (dept.isNullOrEmpty()) emptyList() else list.filter { state.person(it.owner)?.details?.get("department") == dept }
            }
            else -> list
        }
    }
    val clubs = posts.filter { it.kind == "Clubs" }
    val classesToday = vm.entries.count { it.section == "Timetable" && it.data["day"]?.toIntOrNull() == java.time.LocalDate.now().dayOfWeek.value % 7 }
    val tasksToday = vm.entries.count { it.section == "Tasks" && it.data["done"] != "yes" && (it.data["date"] ?: "9999") <= localDateKey(now) }

    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { vm.openProfile(state.me) }.padding(vertical = 2.dp),
                            ) {
                                Icon(Icons.Default.School, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(6.dp))
                                Text(state.hive, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text("What’s ", style = MaterialTheme.typography.headlineLarge)
                                Text("buzzing?", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.tertiary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${me?.name?.split(" ")?.firstOrNull() ?: "Student"}, you have $classesToday classes today and $tasksToday tasks due.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BeeImage(Modifier.size(84.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Create post", onClick = { vm.compose("Hive") })
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val shortcuts = listOf("Campus desk", "Timetable", "Tasks", "Lost & Found", "Find a team", "Study library")
                shortcuts.forEachIndexed { index, item ->
                    SoftButton(item, onClick = { vm.go(Route.Desk(if (index == 0) "" else item)) })
                }
            }
        }
        if (today.isNotEmpty()) {
            item {
                SectionHeading("Today on campus")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    today.take(3).forEach { p ->
                        ClickableCard(onClick = { vm.openPost(p) }) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (p.start <= now) "Live now" else shortTime(p.start), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.width(74.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(p.place + if (vm.hasMark(p.id, "going")) " · Going" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                                Icon(Icons.Default.ArrowForward, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionHeading("Upcoming events", action = "View all") {
                vm.eventView = "Upcoming"
                vm.tab("Events")
            }
        }
        if (events.isEmpty()) {
            item {
                ClickableCard(onClick = { vm.compose("Events") }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Add an event", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(events.take(4), key = { it.id }) { p ->
                        Box(Modifier.width(270.dp)) { PostCard(vm, p) }
                    }
                }
            }
        }
        item {
            SectionHeading("Campus feed", action = "View all") { vm.tab("Feed") }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Latest", "For you", "My department").forEach { t -> Chip(t, vm.feedTab == t, onClick = { vm.feedTab = t }) }
            }
        }
        if (feed.isEmpty()) {
            item { EmptyState(if (vm.feedTab == "Latest") "Share the first college update." else "No matching posts. Check your interests and department in Edit profile.") }
        } else {
            items(feed.take(5), key = { it.id }) { p -> PostCard(vm, p, compact = true) }
        }
        item {
            SectionHeading("Campus clubs", action = "View all") { vm.tab("Clubs") }
        }
        if (clubs.isEmpty()) {
            item { EmptyState("No clubs yet. Start the first one.") }
        } else {
            items(clubs.take(5), key = { it.id }) { p ->
                ClickableCard(onClick = { vm.openPost(p) }) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CoverImage(p.image, p.pic, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(p.tag, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Default.ArrowForward, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(2.dp))
            SoftButton("+ Start a club", onClick = { vm.compose("Clubs") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
fun FeedScreen(vm: AppViewModel) {
    val state = vm.state ?: return
    val now = System.currentTimeMillis()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    val posts = state.posts.filter { it.kind == "Hive" && !it.privateGroup }
    val tags = listOf("All", "Mine") + posts.map { it.tag }.distinct()
    val me = state.person(state.me)
    val feed = posts.sortedWith(
        compareByDescending<Post> { (it.iv("pinned") == "true") && (state.person(it.owner)?.official == true) }
    ).filter { p ->
        when (vm.feedTab) {
            "For you" -> {
                val interests = me?.details?.get("interests")?.lowercase()?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
                p.iv("pinned") == "true" || p.owner == state.me || interests.any { t -> "${p.tag} ${p.title} ${p.body}".lowercase().contains(t) }
            }
            "My department" -> {
                val dept = me?.details?.get("department")
                !dept.isNullOrEmpty() && state.person(p.owner)?.details?.get("department") == dept
            }
            else -> true
        }
    }.filter { p ->
        when (filter) {
            "All" -> true
            "Mine" -> p.owner == state.me || vm.hasMark(p.id, "like")
            else -> p.tag == filter
        }
    }.filter { p ->
        query.isBlank() || "${p.title} ${p.body} ${p.tag} ${p.place}".lowercase().contains(query.trim().lowercase())
    }
    if (now == 0L) Unit
    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Campus feed", style = MaterialTheme.typography.headlineMedium)
                PrimaryButton("Create post", onClick = { vm.compose("Hive") })
            }
        }
        item { SearchBox(query, { query = it }, "Search campus feed") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Latest", "For you", "My department").forEach { t -> Chip(t, vm.feedTab == t, onClick = { vm.feedTab = t }) }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { t -> Chip(t, filter == t, onClick = { filter = t }) }
            }
        }
        if (feed.isEmpty()) {
            item { EmptyState(if (posts.isEmpty()) "Share the first college update." else "No matching posts.") }
        } else {
            items(feed, key = { it.id }) { p -> PostCard(vm, p) }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
fun SavedScreen(vm: AppViewModel) {
    val state = vm.state ?: return
    var query by remember { mutableStateOf("") }
    val saved = state.posts.filter { !it.privateGroup && vm.hasMark(it.id, "save") }
        .filter { query.isBlank() || "${it.title} ${it.body} ${it.tag}".lowercase().contains(query.trim().lowercase()) }
    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Saved posts", style = MaterialTheme.typography.headlineMedium) }
        item { SearchBox(query, { query = it }, "Search saved posts") }
        if (saved.isEmpty()) item { EmptyState("Save a post with the bookmark button to find it here.") }
        items(saved, key = { it.id }) { p -> PostCard(vm, p, compact = true) }
        item { Spacer(Modifier.height(20.dp)) }
    }
}
