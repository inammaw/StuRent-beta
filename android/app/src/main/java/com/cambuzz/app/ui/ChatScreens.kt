package com.cambuzz.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cambuzz.app.AppViewModel
import com.cambuzz.app.data.Entry
import com.cambuzz.app.data.Message
import com.cambuzz.app.data.Post
import com.cambuzz.app.data.localDateKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private val BubbleRadius = 18.dp
private val TailRadius = 5.dp
private val QuoteYellow = Color(0xFFC99D12)

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.7.sp, fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
    )
}

@Composable
private fun ThreadRow(
    person: com.cambuzz.app.data.Person? = null,
    room: Post? = null,
    title: String,
    subtitle: String,
    time: Long?,
    unread: Int,
    pinned: Boolean,
    dense: Boolean = false,
    onClick: () -> Unit,
) {
    val picSize = if (dense) 36.dp else 46.dp
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = if (dense) 4.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (person != null) {
            Avatar(person, picSize)
        } else if (room != null) {
            Box(Modifier.size(picSize).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Groups, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (pinned) {
                    Text("📌 ", style = MaterialTheme.typography.labelSmall)
                }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (time != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(shortTime(time), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (unread > 0) {
                    Spacer(Modifier.width(8.dp))
                    Surface(shape = CircleShape, color = YellowSoft) {
                        Text(
                            "$unread",
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Ink,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InboxScreen(vm: AppViewModel) {
    val state = vm.state ?: return
    val me = state.me
    var query by remember { mutableStateOf("") }
    var directory by remember { mutableStateOf(false) }
    var archivedView by remember { mutableStateOf(false) }
    var newGroup by remember { mutableStateOf(false) }
    val messages = state.messages
    val lastByKey = remember(messages) {
        val map = HashMap<String, Message>()
        for (m in messages) {
            val key = m.club ?: (if (m.sender == me) m.recipient else m.sender) ?: ""
            map[key] = m
        }
        map
    }
    val needle = query.trim().lowercase()
    val rooms = state.posts
        .filter { it.kind == "Clubs" && !it.privateGroup && (it.owner == me || vm.hasMark(it.id, "join")) }
        .filter { !archivedView && it.id !in vm.archived }
        .filter { needle.isEmpty() || it.title.lowercase().contains(needle) }
        .sortedWith(compareByDescending<Post> { it.id in vm.pins }.thenByDescending { lastByKey[it.id]?.time ?: 0L })
    val people = state.people
        .filter { it.id != me }
        .filter { if (archivedView) it.id in vm.archived else it.id !in vm.archived }
        .filter { directory || needle.isNotEmpty() || lastByKey[it.id] != null || archivedView }
        .filter {
            needle.isEmpty() || it.name.lowercase().contains(needle) ||
                (it.username?.lowercase()?.contains(needle.removePrefix("@")) == true)
        }
        .sortedWith(compareByDescending<com.cambuzz.app.data.Person> { it.id in vm.pins }.thenByDescending { lastByKey[it.id]?.time ?: 0L })

    val cardShape = RoundedCornerShape(24.dp)
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp).clip(cardShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, cardShape),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Messages", style = MaterialTheme.typography.headlineMedium)
                SoftButton(if (directory) "Recent" else "New message", onClick = { directory = !directory; archivedView = false; query = "" }, selected = directory)
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(if (directory) "Name or @username" else "Name, @username or club") },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            )
        }
        item {
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton("+  New group", onClick = { newGroup = true }, modifier = Modifier.weight(1f))
                if (!directory) {
                    SoftButton(if (archivedView) "Back to recent" else "Archived chats", onClick = { archivedView = !archivedView; query = "" }, selected = archivedView, modifier = Modifier.weight(1f))
                }
            }
        }
        if (!directory && !archivedView) {
            item { SectionLabel("Groups & clubs") }
            if (rooms.isEmpty()) {
                item { SoftButton("Explore clubs →", onClick = { vm.tab("Clubs") }, modifier = Modifier.fillMaxWidth()) }
            }
            items(rooms, key = { "room-" + it.id }) { p ->
                val last = lastByKey[p.id]
                ThreadRow(
                    room = p,
                    title = p.title,
                    subtitle = if (last == null) "Open group" else if (vm.previews) last.announcement ?: last.body else "Club update",
                    time = last?.time,
                    unread = 0,
                    pinned = p.id in vm.pins,
                    dense = vm.compactInbox,
                    onClick = { vm.openChat(room = p.id) },
                )
            }
        }
        item { SectionLabel(when { directory -> "Classmates"; archivedView -> "Archived chats"; else -> "Recent chats" }) }
        if (people.isEmpty()) item { EmptyState(if (needle.isNotEmpty()) "No matches." else "Choose New message to find a classmate.") }
        items(people, key = { "person-" + it.id }) { u ->
            val last = lastByKey[u.id]
            val unreadCount = messages.count { it.sender == u.id && it.recipient == me && !it.seen }
            val sub = buildString {
                if (!u.username.isNullOrEmpty() && last == null) append("@${u.username}")
                val preview = if (vm.previews) last?.body else if (last != null) "New message" else null
                if (!preview.isNullOrEmpty()) append(preview)
                if (isEmpty()) append("Start a conversation")
            }
            ThreadRow(person = u, title = u.name, subtitle = sub, time = last?.time, unread = unreadCount, pinned = u.id in vm.pins, dense = vm.compactInbox, onClick = { vm.openChat(peer = u.id) })
        }
        item { Spacer(Modifier.height(10.dp)) }
    }

    if (newGroup) NewGroupDialog(vm, onClose = { newGroup = false })
}

@Composable
private fun NewGroupDialog(vm: AppViewModel, onClose: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AppDialog(onClose = onClose) {
        DialogHeader("New group", onClose)
        AppTextField("Group name", name, { name = it }, Modifier.fillMaxWidth(), maxLength = 80)
        Spacer(Modifier.height(8.dp))
        Text("Only members can see this chat.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        PrimaryButton(
            "Create group",
            onClick = {
                vm.roomOp("Create", title = name) { id ->
                    onClose()
                    vm.openChat(room = id)
                }
            },
            enabled = name.trim().isNotEmpty() && !vm.busy,
            modifier = Modifier.fillMaxWidth(),
        )
        if (vm.error != null) {
            Spacer(Modifier.height(8.dp))
            Text(vm.error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun MessageActionIcon(label: String, onClick: () -> Unit, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant, icon: @Composable () -> Unit) {
    Box(Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        icon()
    }
}

@Composable
fun ChatScreen(vm: AppViewModel, peer: String?, room: String?) {
    val state = vm.state ?: return
    val context = LocalContext.current
    val me = state.me
    val club = state.posts.firstOrNull { it.id == room }
    val other = state.person(peer)
    val leads = club != null && vm.leads(club)
    val conversation = state.messages.filter { m ->
        if (room != null) m.club == room
        else if (peer != null) m.club == null && (m.sender == peer || m.recipient == peer)
        else false
    }
    var limit by remember(peer, room) { mutableStateOf(60) }
    var menuOpen by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var within by remember { mutableStateOf("") }
    var mediaOnly by remember { mutableStateOf(false) }
    val needle = within.trim().lowercase()
    val filtered = conversation.filter { m ->
        (!mediaOnly || !m.image.isNullOrEmpty()) &&
            ((m.announcement ?: "") + " " + m.body).lowercase().contains(needle)
    }
    val visible = filtered.takeLast(limit)
    val ids = visible.filter { !it.local }.map { it.id }
    LaunchedEffect(ids.joinToString(",")) { vm.loadReactions(ids) }
    // Realtime updates arrive at once. The small thread read is the fallback
    // and runs less often while the Realtime socket is connected.
    LaunchedEffect(peer, room) {
        if (vm.foreground) vm.pollThread(peer, room)
        while (true) {
            delay(if (vm.realtimeConnected) 8_000L else 2_000L)
            if (vm.foreground) vm.pollThread(peer, room)
        }
    }

    var draft by remember(peer, room) { mutableStateOf("") }
    var replyTo by remember(peer, room) { mutableStateOf<String?>(null) }
    var attachment by remember(peer, room) { mutableStateOf<android.net.Uri?>(null) }
    var pickerFor by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Message?>(null) }
    var actionsFor by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    LaunchedEffect(visible.size, visible.lastOrNull()?.id) {
        if (visible.isNotEmpty()) listState.scrollToItem(visible.size - 1)
    }
    val pickAttachment = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) attachment = uri
    }
    var cameraUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var recordingSeconds by remember { mutableIntStateOf(0) }

    fun sendDraft() {
        if (draft.isBlank() && attachment == null) return
        vm.sendMessage(draft, peer, room, replyTo, attachment) {
            draft = ""
            replyTo = null
            attachment = null
        }
    }

    fun startRecording() {
        if (recorder != null || vm.busy) return
        val file = File(File(context.cacheDir, "voice").apply { mkdirs() }, "rec-${System.currentTimeMillis()}.m4a")
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64000)
            r.setAudioSamplingRate(44100)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            recordingFile = file
            recordingSeconds = 0
        } catch (_: Exception) {
            try {
                r.release()
            } catch (_: Exception) {
            }
            file.delete()
            vm.notice = "Could not start recording."
        }
    }

    fun stopRecording(send: Boolean) {
        val r = recorder ?: return
        recorder = null
        val file = recordingFile
        recordingFile = null
        val seconds = recordingSeconds
        recordingSeconds = 0
        var ok = true
        try {
            r.stop()
        } catch (_: Exception) {
            ok = false
        }
        try {
            r.release()
        } catch (_: Exception) {
        }
        if (file == null) return
        if (!ok || !send) {
            file.delete()
            return
        }
        if (seconds < 1) {
            file.delete()
            vm.notice = "Hold the mic longer to record."
            return
        }
        vm.sendVoice(file, peer, room, replyTo) { replyTo = null }
    }

    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraUri
        cameraUri = null
        if (ok && uri != null) {
            vm.sendMessage("", peer, room, replyTo, uri) { replyTo = null }
        }
    }
    val recordPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else vm.notice = "Allow microphone access to send voice messages."
    }
    LaunchedEffect(recordingFile) {
        while (recordingFile != null) {
            delay(1000)
            recordingSeconds += 1
            if (recordingSeconds >= 120) stopRecording(send = true)
        }
    }
    val blocked = peer != null && vm.ownActivity("block", peer) != null
    val lockedForMe = club != null && club.locked && !leads
    val density = LocalDensity.current
    val swipeMax = with(density) { 76.dp.toPx() }
    val swipeArm = with(density) { 46.dp.toPx() }

    Column(Modifier.fillMaxSize()) {
        // Thread header
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable {
                        if (peer != null) vm.openProfile(peer) else if (club != null && !club.privateGroup) vm.openClub(club)
                    }.padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (peer != null) Avatar(other, 38.dp) else {
                        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Icon(Icons.Default.Groups, null, Modifier.padding(6.dp).size(18.dp))
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(club?.title ?: other?.name ?: "Student", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when {
                                club == null -> state.hive
                                club.locked -> "Admins only"
                                club.privateGroup -> "Private group"
                                else -> "Club room"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val target = peer ?: room
                if (target != null) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "Conversation options") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (club != null && leads) {
                                DropdownMenuItem(
                                    text = { Text("Manage room") },
                                    leadingIcon = { Icon(Icons.Default.Settings, null) },
                                    onClick = { menuOpen = false; if (!club.privateGroup) vm.openClub(club) },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(if (peer != null) "View profile" else if (club?.privateGroup == true) "Group details" else "View club") },
                                onClick = {
                                    menuOpen = false
                                    if (peer != null) vm.openProfile(peer) else if (club != null && !club.privateGroup) vm.openClub(club)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Search messages") },
                                leadingIcon = { Icon(Icons.Default.Search, null) },
                                onClick = { menuOpen = false; searching = !searching; if (!searching) within = "" },
                            )
                            DropdownMenuItem(
                                text = { Text(if (mediaOnly) "All messages" else "Shared photos") },
                                leadingIcon = { Icon(Icons.Default.Image, null) },
                                onClick = { menuOpen = false; mediaOnly = !mediaOnly },
                            )
                            DropdownMenuItem(
                                text = { Text(if (target in vm.archived) "Unarchive" else "Archive conversation") },
                                leadingIcon = { Icon(Icons.Default.Archive, null) },
                                onClick = { menuOpen = false; vm.toggleArchive(target) },
                            )
                            DropdownMenuItem(
                                text = { Text(if (target in vm.pins) "Unpin conversation" else "Pin conversation") },
                                leadingIcon = { Icon(Icons.Default.PushPin, null) },
                                onClick = { menuOpen = false; vm.togglePin(target) },
                            )
                            DropdownMenuItem(
                                text = { Text(if (vm.ownActivity("mute", peer, room) != null) "Unmute" else "Mute") },
                                leadingIcon = { Icon(Icons.Default.NotificationsOff, null) },
                                onClick = { menuOpen = false; vm.act("mute", peer, room) },
                            )
                            if (peer != null) {
                                DropdownMenuItem(
                                    text = { Text(if (vm.ownActivity("block", peer) != null) "Unblock" else "Block") },
                                    leadingIcon = { Icon(Icons.Default.Block, null) },
                                    onClick = { menuOpen = false; vm.act("block", peer) },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Report", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Default.Flag, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menuOpen = false; vm.act("report", peer, room) },
                            )
                        }
                    }
                }
            }
        }

        if (searching) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = within,
                    onValueChange = { within = it },
                    placeholder = { Text("Search messages") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                )
                IconButton(onClick = { searching = false; within = "" }) { Icon(Icons.Default.Close, "Close search") }
            }
        }
        if (mediaOnly) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                Chip("Shared photos ✕", true, onClick = { mediaOnly = false })
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (filtered.size > limit) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.Center) {
                            SoftButton("Earlier messages", onClick = {
                                if (vm.historyDepth <= 60) vm.loadEarlier()
                                limit += 60
                            }, enabled = !vm.busy)
                        }
                    }
                }
                if (visible.isEmpty()) {
                    item { EmptyState(if (needle.isNotEmpty()) "No messages match." else if (mediaOnly) "No shared photos yet." else "Start the conversation.") }
                }
                itemsIndexed(visible, key = { _, m -> m.id }) { index, m ->
                    val mine = m.sender == me
                    val prev = visible.getOrNull(index - 1)
                    val next = visible.getOrNull(index + 1)
                    val continued = prev != null && prev.sender == m.sender && m.time - prev.time < 180000 && localDateKey(prev.time) == localDateKey(m.time) && m.announcement.isNullOrEmpty()
                    val groupEnd = !(next != null && next.sender == m.sender && next.time - m.time < 180000 && localDateKey(next.time) == localDateKey(m.time) && next.announcement.isNullOrEmpty() && m.announcement.isNullOrEmpty())
                    val newDay = prev == null || localDateKey(prev.time) != localDateKey(m.time)
                    var dragX by remember(m.id) { mutableFloatStateOf(0f) }
                    val actionsOpen = actionsFor == m.id
                    val armed = dragX >= swipeArm

                    Column(Modifier.fillMaxWidth()) {
                        if (newDay) {
                            Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
                                Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                    Text(
                                        eventDateLabel(m.time),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth()) {
                            // Reply icon revealed by swiping right.
                            Surface(
                                shape = CircleShape,
                                color = if (armed) YellowSoft else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, if (armed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.align(Alignment.CenterStart).size(30.dp)
                                    .graphicsLayer {
                                        val progress = (dragX / swipeArm).coerceIn(0f, 1f)
                                        alpha = progress
                                        scaleX = 0.7f + 0.38f * progress
                                        scaleY = 0.7f + 0.38f * progress
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Reply, null, Modifier.size(17.dp), tint = if (armed) Ink else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .align(if (mine) Alignment.CenterEnd else Alignment.CenterStart)
                                    .padding(start = if (mine) 0.dp else 0.dp)
                                    .graphicsLayer { translationX = dragX }
                                    .widthIn(max = 300.dp),
                                horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
                            ) {
                                val bubbleShape = RoundedCornerShape(
                                    topStart = BubbleRadius,
                                    topEnd = BubbleRadius,
                                    bottomStart = if (!mine && groupEnd) TailRadius else BubbleRadius,
                                    bottomEnd = if (mine && groupEnd) TailRadius else BubbleRadius,
                                )
                                val textColor = if (mine) Ink else MaterialTheme.colorScheme.onSurface
                                val stampColor = if (mine) Ink.copy(alpha = 0.62f) else MaterialTheme.colorScheme.onSurfaceVariant
                                val night = MaterialTheme.colorScheme.background.luminance() < 0.5f
                                Surface(
                                    shape = bubbleShape,
                                    color = if (mine) YellowSoft else MaterialTheme.colorScheme.surface,
                                    border = if (mine && m.failed) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else if (mine) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    shadowElevation = 1.dp,
                                    modifier = Modifier
                                        .clickable { actionsFor = if (actionsFor == m.id) "" else m.id }
                                        .pointerInput(m.id) {
                                            detectHorizontalDragGestures(
                                                onDragStart = { actionsFor = "" },
                                                onHorizontalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragX = (dragX + dragAmount).coerceIn(0f, swipeMax)
                                                },
                                                onDragEnd = {
                                                    if (!m.local && dragX >= swipeArm) {
                                                        replyTo = m.id
                                                        actionsFor = ""
                                                    }
                                                    dragX = 0f
                                                },
                                                onDragCancel = { dragX = 0f },
                                            )
                                        },
                                ) {
                                    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp)) {
                                        if (room != null && !continued) {
                                            Text(
                                                state.name(m.sender),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (mine) Ink.copy(alpha = 0.75f) else MaterialTheme.colorScheme.tertiary,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.clickable { vm.openProfile(m.sender) },
                                            )
                                        }
                                        if (!m.announcement.isNullOrEmpty()) {
                                            Text(m.announcement, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = textColor)
                                        }
                                        if (!m.reply.isNullOrEmpty()) {
                                            val quoted = conversation.firstOrNull { it.id == m.reply }?.body ?: "Earlier message"
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (mine) Color.White.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            ) {
                                                Row(Modifier.heightIn(min = 28.dp)) {
                                                    Box(Modifier.width(3.dp).heightIn(min = 28.dp).background(if (mine) Color(0xFFA07C00) else if (night) Color(0xFFE6B822) else QuoteYellow))
                                                    Text(
                                                        quoted,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (mine) Ink.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                        if (!m.image.isNullOrEmpty()) {
                                            Spacer(Modifier.height(3.dp))
                                            AsyncImage(model = m.image, contentDescription = "Attachment", contentScale = ContentScale.Crop, modifier = Modifier.widthIn(max = 240.dp).heightIn(max = 220.dp).clip(RoundedCornerShape(10.dp)))
                                        }
                                        if (!m.audio.isNullOrEmpty()) {
                                            Spacer(Modifier.height(3.dp))
                                            VoiceNote(vm, m.audio, mine)
                                        }
                                        if (m.body.isNotEmpty() && m.audio.isNullOrEmpty()) Text(m.body, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 21.sp), color = textColor)
                                        if (!m.document.isNullOrEmpty()) {
                                            Text(
                                                "Download PDF",
                                                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                                    vm.downloadDocument(m.document) { res ->
                                                        res.onSuccess { file ->
                                                            openPdfFile(context, file)
                                                            vm.notice = "PDF downloaded."
                                                        }.onFailure { vm.notice = "PDF unavailable" }
                                                    }
                                                }.padding(vertical = 6.dp),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (mine) Ink else MaterialTheme.colorScheme.tertiary,
                                            )
                                        }
                                        Row(Modifier.align(Alignment.End).padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                shortTime(m.time),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = stampColor,
                                            )
                                            if (mine) {
                                                Spacer(Modifier.width(3.dp))
                                                when {
                                                    m.pending -> Text(
                                                        "…",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                                                        color = stampColor,
                                                    )
                                                    m.failed -> Text(
                                                        "Retry",
                                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { vm.retryMessage(m.id) }.padding(horizontal = 2.dp),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                                                        color = MaterialTheme.colorScheme.error,
                                                    )
                                                    else -> Text(
                                                        if (m.seen) "✓✓" else "✓",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                                                        color = if (m.seen) Color(0xFF165941) else stampColor,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                // Reactions pill under the bubble.
                                val messageReactions = vm.reactions.filter { it.message == m.id }
                                val grouped = messageReactions.groupBy { it.emoji }
                                if (!m.local && (grouped.isNotEmpty() || pickerFor == m.id)) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.padding(top = 3.dp),
                                    ) {
                                        Row(Modifier.padding(horizontal = 4.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                            val choices = if (pickerFor == m.id) listOf("👍", "❤️", "😂", "🎉", "😮", "🙏") else grouped.keys.toList()
                                            choices.forEach { emoji ->
                                                val count = grouped[emoji]?.size ?: 0
                                                val ownReaction = messageReactions.any { it.student == me && it.emoji == emoji }
                                                Row(
                                                    Modifier.clip(RoundedCornerShape(999.dp)).background(if (ownReaction) YellowSoft else Color.Transparent).clickable {
                                                        vm.react(m.id, emoji)
                                                        pickerFor = ""
                                                    }.padding(horizontal = 6.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(emoji, style = MaterialTheme.typography.labelMedium)
                                                    if (count > 0) {
                                                        Spacer(Modifier.width(2.dp))
                                                        Text("$count", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (ownReaction) Ink else MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                // Compact action row (tap a bubble to toggle on phones, always shown for the latest accessibility path).
                                if (actionsOpen && !m.local) {
                                    Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                        val savedMsg = vm.entries.firstOrNull { it.section == "Stars" && it.data["message"] == m.id }
                                        MessageActionIcon("React", onClick = { pickerFor = if (pickerFor == m.id) "" else m.id }) { Icon(Icons.Default.EmojiEmotions, "React", Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                        MessageActionIcon(if (savedMsg != null) "Unstar" else "Star", onClick = {
                                            if (savedMsg != null) vm.saveEntry(savedMsg, del = true)
                                            else vm.saveEntry(
                                                Entry(
                                                    id = UUID.randomUUID().toString(),
                                                    label = state.name(m.sender).take(90),
                                                    section = "Stars",
                                                    data = mapOf("message" to m.id, "text" to m.body.take(600)),
                                                )
                                            )
                                        }) { Icon(if (savedMsg != null) Icons.Default.Star else Icons.Default.StarBorder, "Star", Modifier.size(16.dp), tint = if (savedMsg != null) if (night) Color(0xFFFFD970) else Color(0xFF9E6B00) else MaterialTheme.colorScheme.onSurfaceVariant) }
                                        if (!mine) {
                                            MessageActionIcon("Report", onClick = {
                                                vm.act("report", m.sender, room, "Reported message")
                                                actionsFor = ""
                                            }) { Icon(Icons.Default.Flag, "Report", Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                        }
                                        if (leads && !m.announcement.isNullOrEmpty()) {
                                            MessageActionIcon("Remove", onClick = { deleteTarget = m }) { Icon(Icons.Default.Delete, "Remove", Modifier.size(15.dp), tint = MaterialTheme.colorScheme.error) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Composer: no white strip or outline, so it blends into the chat.
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 10.dp, vertical = 8.dp)) {
                if (replyTo != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    ) {
                        Row(Modifier.heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(3.dp).height(32.dp).background(QuoteYellow))
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Default.Reply, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Replying to ${(conversation.firstOrNull { it.id == replyTo }?.body ?: "message").take(48)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(onClick = { replyTo = null }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.Close, "Cancel reply", modifier = Modifier.size(14.dp)) }
                        }
                    }
                }
                if (attachment != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    ) {
                        Row(Modifier.padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Attachment selected", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            IconButton(onClick = { attachment = null }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.Close, "Remove attachment", modifier = Modifier.size(14.dp)) }
                        }
                    }
                }
                when {
                    lockedForMe -> Text("Only admins can send messages in this room.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    blocked && peer != null -> SoftButton("Unblock to message", onClick = { vm.act("block", peer) })
                    recordingFile != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircleIconButton(Icons.Default.Delete, "Cancel recording", true) { stopRecording(false) }
                        Spacer(Modifier.width(10.dp))
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(9.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
                            Spacer(Modifier.width(8.dp))
                            Text("Recording ${clock(recordingSeconds * 1000)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface).clickable { stopRecording(true) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Send, "Send voice message", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.surface)
                        }
                    }
                    else -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircleIconButton(Icons.Default.Add, "Attach PDF or photo", !vm.busy) {
                            pickAttachment.launch(arrayOf("image/jpeg", "image/png", "image/webp", "application/pdf"))
                        }
                        Spacer(Modifier.width(6.dp))
                        CircleIconButton(Icons.Default.PhotoCamera, "Take a photo", !vm.busy) {
                            try {
                                val uri = newCameraUri(context)
                                cameraUri = uri
                                takePhoto.launch(uri)
                            } catch (_: Exception) {
                                vm.notice = "No camera app found."
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { v ->
                                draft = v.take(1400)
                                if (peer != null && v.isNotBlank() && v.length % 12 == 0) {
                                    scope.launch {
                                        try {
                                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                vm.api.rpc("signal_typing", org.json.JSONObject().put("peer", peer))
                                            }
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            },
                            placeholder = { Text("Write a message…", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(imeAction = if (vm.sendEnter) ImeAction.Send else ImeAction.Default),
                            keyboardActions = KeyboardActions(onSend = { sendDraft() }),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            ),
                        )
                        Spacer(Modifier.width(6.dp))
                        if (draft.isNotBlank() || attachment != null) {
                            Box(
                                Modifier.size(42.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface)
                                    .clickable { sendDraft() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Send, "Send", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.surface)
                            }
                        } else {
                            Box(
                                Modifier.size(42.dp).clip(CircleShape).background(Yellow)
                                    .clickable(enabled = !vm.busy) {
                                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRecording()
                                        else recordPermission.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Mic, "Record voice message", Modifier.size(20.dp), tint = Ink)
                            }
                        }
                    }
                }
        }
    }

    deleteTarget?.let { m ->
        ConfirmDialog(
            title = "Remove message?",
            text = if (!m.announcement.isNullOrEmpty()) "Remove this announcement from both chat and the club page?" else "Remove this message for everyone?",
            confirm = "Remove",
            danger = true,
            onConfirm = { vm.deleteMessage(m.id) },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun CircleIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
    }
}

/** Plays a voice note that is stored in the private documents bucket. */
@Composable
private fun VoiceNote(vm: AppViewModel, path: String, mine: Boolean) {
    var file by remember(path) { mutableStateOf<File?>(null) }
    var failed by remember(path) { mutableStateOf(false) }
    var playing by remember(path) { mutableStateOf(false) }
    var duration by remember(path) { mutableIntStateOf(0) }
    var position by remember(path) { mutableIntStateOf(0) }
    var player by remember(path) { mutableStateOf<MediaPlayer?>(null) }
    LaunchedEffect(path) {
        vm.downloadAudio(path) { res ->
            res.onSuccess { file = it }.onFailure { failed = true }
        }
    }
    LaunchedEffect(file) {
        val f = file ?: return@LaunchedEffect
        try {
            val mp = MediaPlayer()
            mp.setDataSource(f.absolutePath)
            mp.prepare()
            duration = mp.duration.coerceAtLeast(0)
            mp.setOnCompletionListener {
                playing = false
                position = 0
                it.seekTo(0)
            }
            player = mp
        } catch (_: Exception) {
            failed = true
        }
    }
    DisposableEffect(path) {
        onDispose {
            try {
                player?.release()
            } catch (_: Exception) {
            }
            player = null
        }
    }
    LaunchedEffect(playing) {
        while (playing) {
            try {
                position = player?.currentPosition ?: 0
            } catch (_: Exception) {
            }
            delay(100)
        }
    }
    val tint = if (mine) Ink else MaterialTheme.colorScheme.onSurface
    val track = if (mine) Color.White.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (mine) Color.White.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.widthIn(min = 190.dp).padding(top = 3.dp),
    ) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(if (mine) Ink else Yellow)
                    .clickable(enabled = player != null) {
                        val mp = player ?: return@clickable
                        try {
                            if (mp.isPlaying) {
                                mp.pause()
                                playing = false
                            } else {
                                mp.start()
                                playing = true
                            }
                        } catch (_: Exception) {
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    if (playing) "Pause voice message" else "Play voice message",
                    Modifier.size(20.dp),
                    tint = if (mine) Color.White else Ink,
                )
            }
            Spacer(Modifier.width(8.dp))
            LinearProgressIndicator(
                progress = { if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f },
                modifier = Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(999.dp)),
                color = tint,
                trackColor = track,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    failed -> "Unavailable"
                    player == null -> "Loading…"
                    else -> clock(duration)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (mine) Ink.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun clock(ms: Int): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}
