package com.cambuzz.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cambuzz.app.AppViewModel
import com.cambuzz.app.data.parseIso
import java.time.Instant

val campusBoards = listOf(
    "Lost & Found", "Find a team", "Study library", "Study groups", "Opportunities",
    "Campus directory", "Mentorship", "Polls", "Sports", "Giveaways", "Projects",
    "Carpool", "Questions",
)

val marketTags = listOf(
    "Textbooks", "Stationery", "Electronics", "Rental", "Services", "Help", "Homework",
    "Assignments", "Research papers", "Calculators", "Lab equipment", "Drawing instruments",
    "Uniforms", "Hostel essentials", "Furniture", "Sports equipment", "Tutoring",
    "Printing", "Project components", "Photography", "Free items", "Other",
)

@Composable
fun ComposeScreen(vm: AppViewModel, kind: String, initialBoard: String, editingId: String?) {
    val state = vm.state ?: return
    val me = state.person(state.me)
    val editing = state.posts.firstOrNull { it.id == editingId }
    val info = editing?.info ?: emptyMap()

    var title by remember { mutableStateOf(editing?.title ?: "") }
    var body by remember { mutableStateOf(editing?.body ?: "") }
    var tag by remember { mutableStateOf(editing?.tag ?: if (kind == "Market") "Textbooks" else "") }
    var place by remember { mutableStateOf(editing?.place ?: "") }
    var pic by remember { mutableStateOf((editing?.pic ?: 9).toString()) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var photo2 by remember { mutableStateOf<Uri?>(null) }
    var photo3 by remember { mutableStateOf<Uri?>(null) }
    var remove2 by remember { mutableStateOf(false) }
    var remove3 by remember { mutableStateOf(false) }
    var board by remember { mutableStateOf(initialBoard.ifEmpty { info["board"] ?: "" }) }
    var location by remember { mutableStateOf(info["location"] ?: "") }
    var skills by remember { mutableStateOf(info["skills"] ?: "") }
    var resource by remember { mutableStateOf(info["resource"] ?: "") }
    var due by remember { mutableStateOf(info["due"] ?: "") }
    var options by remember { mutableStateOf(info["options"] ?: "") }
    var subject by remember { mutableStateOf(info["subject"] ?: "") }
    var reportType by remember { mutableStateOf(info["reportType"] ?: "") }
    var start by remember { mutableStateOf(editing?.start?.takeIf { it > 0 }) }
    var end by remember { mutableStateOf(parseIso(info["end"]).takeIf { it > 0 }) }
    var meeting by remember { mutableStateOf(parseIso(info["meeting"]).takeIf { it > 0 }) }
    var status by remember { mutableStateOf(info["status"] ?: "Scheduled") }
    var organiser by remember { mutableStateOf(info["organiser"] ?: "") }
    var applicationUrl by remember { mutableStateOf(info["applicationUrl"] ?: "") }
    var resourcesUrl by remember { mutableStateOf(info["resourcesUrl"] ?: "") }
    var mapUrl by remember { mutableStateOf(info["mapUrl"] ?: "") }
    var access by remember { mutableStateOf(info["access"] ?: "Open") }
    var listingType by remember { mutableStateOf(info["listingType"] ?: "Selling") }
    var price by remember { mutableStateOf(info["price"] ?: "") }
    var condition by remember { mutableStateOf(info["condition"] ?: "Good") }
    var marketStatus by remember { mutableStateOf(info["status"] ?: "Available") }
    var pinned by remember { mutableStateOf(info["pinned"] == "true") }
    var localError by remember { mutableStateOf("") }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) imageUri = uri }
    val pick2 = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) { photo2 = uri; remove2 = false } }
    val pick3 = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) { photo3 = uri; remove3 = false } }

    val myClubs = state.posts.filter { it.kind == "Clubs" && it.owner == state.me }
    val coverOptions = listOf("9" to "Workshop", "0" to "Music", "4" to "Football", "1" to "Basketball", "5" to "Writing", "8" to "Photography")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        // Cover photo
        val coverUrl = when {
            imageUri != null -> imageUri.toString()
            !editing?.image.isNullOrEmpty() -> editing?.image
            else -> null
        }
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp)) {
                Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(12.dp))) {
                    if (coverUrl != null) {
                        AsyncImage(model = coverUrl, contentDescription = "Preview", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        CoverImage(null, pic.toIntOrNull() ?: 9, Modifier.fillMaxSize())
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftButton(
                        when {
                            kind == "Events" -> if (coverUrl != null) "Change poster" else "Add event poster"
                            kind == "Clubs" -> if (coverUrl != null) "Change image" else "Add club image"
                            kind == "Market" -> if (coverUrl != null) "Change photo" else "Add product photo"
                            else -> if (coverUrl != null) "Change post image" else "Add post image"
                        },
                        onClick = { pickImage.launch("image/*") },
                    )
                }
                Text("JPEG, PNG or WebP · Up to 8 MB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }

        if (kind == "Market") {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProductPhotoBox(
                    label = "Photo 2",
                    picked = photo2,
                    existing = editing?.gallery?.getOrNull(0)?.takeIf { !remove2 },
                    onPick = { pick2.launch("image/*") },
                    onRemove = { remove2 = true; photo2 = null },
                    modifier = Modifier.weight(1f),
                )
                ProductPhotoBox(
                    label = "Photo 3",
                    picked = photo3,
                    existing = editing?.gallery?.getOrNull(1)?.takeIf { !remove3 },
                    onPick = { pick3.launch("image/*") },
                    onRemove = { remove3 = true; photo3 = null },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (kind != "Hive" && imageUri == null) {
            Spacer(Modifier.height(10.dp))
            SelectField("Default cover (used without a photo)", pic, coverOptions, { pic = it }, Modifier.fillMaxWidth())
        }

        if (kind == "Hive") {
            Spacer(Modifier.height(12.dp))
            SelectField("Board", board, listOf("" to "No board") + campusBoards.map { it to it }, { board = it }, Modifier.fillMaxWidth())
            if (board.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                if (board == "Polls") {
                    AppTextField("Choices (one per line, 2–6)", options, { options = it }, Modifier.fillMaxWidth(), singleLine = false, maxLength = 1000)
                    Spacer(Modifier.height(8.dp))
                    if (due.isEmpty()) {
                        DateOnlyField("Close poll after (optional)", due, { due = it }, Modifier.fillMaxWidth())
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Closes ${due}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            SoftButton("Clear", onClick = { due = "" })
                        }
                    }
                } else {
                    if (board == "Lost & Found") {
                        SelectField("Report type", reportType, listOf("Lost" to "Lost", "Found" to "Found"), { reportType = it }, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        AppTextField("Location", location, { location = it }, Modifier.fillMaxWidth(), maxLength = 100)
                        Spacer(Modifier.height(8.dp))
                    }
                    if (board == "Find a team" || board == "Study groups" || board == "Projects" || board == "Sports" || board == "Carpool" || board == "Giveaways" || board == "Mentorship" || board == "Opportunities") {
                        AppTextField("Skills or requirements", skills, { skills = it }, Modifier.fillMaxWidth(), maxLength = 120)
                        Spacer(Modifier.height(8.dp))
                    }
                    if (board == "Study library" || board == "Study groups" || board == "Campus directory" || board == "Opportunities" || board == "Mentorship" || board == "Questions") {
                        AppTextField("Subject", subject, { subject = it }, Modifier.fillMaxWidth(), maxLength = 100)
                        Spacer(Modifier.height(8.dp))
                    }
                    AppTextField("External resource link (https://…)", resource, { resource = it }, Modifier.fillMaxWidth(), maxLength = 300, keyboardType = KeyboardType.Uri)
                    Spacer(Modifier.height(8.dp))
                    if (due.isEmpty()) {
                        DateOnlyField("Close or due date (optional)", due, { due = it }, Modifier.fillMaxWidth())
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Closes ${due}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            SoftButton("Clear", onClick = { due = "" })
                        }
                    }
                }
            }
            if (me?.official == true) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { pinned = !pinned }) {
                    Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                    Text("Pin official announcement", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        AppTextField("Title", title, { title = it }, Modifier.fillMaxWidth(), maxLength = 95)
        Spacer(Modifier.height(10.dp))
        if (kind == "Market") {
            SelectField("Category", tag, marketTags.map { it to it }, { tag = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            SelectField("Listing type", listingType, listOf("Selling", "Renting", "Service", "Wanted").map { it to it }, { listingType = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            AppTextField(
                when (listingType) {
                    "Renting" -> "Daily rental in ₹"
                    "Wanted" -> "Budget in ₹"
                    "Service" -> "Rate in ₹"
                    else -> "Price in ₹ (optional for exchanges)"
                },
                price,
                { price = it.filter { ch -> ch.isDigit() }.take(7) },
                Modifier.fillMaxWidth(),
                keyboardType = KeyboardType.Number,
            )
            if (listingType == "Selling" || listingType == "Renting") {
                Spacer(Modifier.height(10.dp))
                SelectField("Condition", condition, listOf("New", "Good", "Worn", "Service").map { it to it }, { condition = it }, Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(10.dp))
            SelectField("Availability", marketStatus, listOf("Available", "Reserved", "Sold").map { it to it }, { marketStatus = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            AppTextField("Pickup or exchange terms", place, { place = it }, Modifier.fillMaxWidth(), maxLength = 100)
            Spacer(Modifier.height(10.dp))
        } else {
            AppTextField("Category", tag, { tag = it }, Modifier.fillMaxWidth(), placeholder = "Sports, books, scribes…", maxLength = 32)
            Spacer(Modifier.height(10.dp))
        }

        if (kind == "Clubs") {
            AppTextField("Club recruitment form (https://…)", applicationUrl, { applicationUrl = it }, Modifier.fillMaxWidth(), maxLength = 300, keyboardType = KeyboardType.Uri)
            Spacer(Modifier.height(10.dp))
            AppTextField("Public resource library (https://…)", resourcesUrl, { resourcesUrl = it }, Modifier.fillMaxWidth(), maxLength = 300, keyboardType = KeyboardType.Uri)
            Spacer(Modifier.height(10.dp))
            DateTimeField("Next meeting (optional)", meeting, { meeting = it }, Modifier.fillMaxWidth(), clearable = true)
            Spacer(Modifier.height(10.dp))
            SelectField("Recruitment", access, listOf("Open", "Approval", "Closed").map { it to it }, { access = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            AppTextField("Location", place, { place = it }, Modifier.fillMaxWidth(), maxLength = 100)
            Spacer(Modifier.height(10.dp))
        }

        if (kind == "Events") {
            SelectField(
                "Host club",
                organiser,
                listOf("" to "Independent event") + myClubs.map { it.id to it.title },
                { organiser = it },
                Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            AppTextField("Registration form (https://…)", applicationUrl, { applicationUrl = it }, Modifier.fillMaxWidth(), maxLength = 300, keyboardType = KeyboardType.Uri)
            Spacer(Modifier.height(10.dp))
            AppTextField("Venue map link (https://…)", mapUrl, { mapUrl = it }, Modifier.fillMaxWidth(), maxLength = 300, keyboardType = KeyboardType.Uri)
            Spacer(Modifier.height(10.dp))
            DateTimeField("Starts", start, { start = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            DateTimeField("Ends (optional)", end, { end = it }, Modifier.fillMaxWidth(), clearable = true)
            Spacer(Modifier.height(10.dp))
            SelectField("Status", status, listOf("Scheduled", "Cancelled").map { it to it }, { status = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            AppTextField("Location", place, { place = it }, Modifier.fillMaxWidth(), maxLength = 100)
            Spacer(Modifier.height(10.dp))
        }

        AppTextField("Description", body, { body = it }, Modifier.fillMaxWidth(), singleLine = false, maxLength = 1800)

        if (localError.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(localError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        if (vm.error != null) {
            Spacer(Modifier.height(8.dp))
            Text(vm.error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            if (vm.busy) "Publishing…" else if (editing != null) "Save changes" else "Publish",
            onClick = {
                localError = ""
                if (title.trim().isEmpty() || body.trim().isEmpty() || tag.trim().isEmpty()) {
                    localError = "Complete the required fields."
                    return@PrimaryButton
                }
                val fields = LinkedHashMap<String, String>()
                fields["title"] = title.trim()
                fields["body"] = body.trim()
                fields["tag"] = tag.trim()
                if (kind == "Hive") {
                    if (board.isNotEmpty()) {
                        fields["board"] = board
                        if (board == "Polls") {
                            val list = options.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                            if (list.size < 2 || list.size > 6 || list.any { it.length > 64 } || list.distinct().size != list.size) {
                                localError = "Enter 2–6 distinct choices up to 64 characters each."
                                return@PrimaryButton
                            }
                            fields["options"] = list.joinToString("\n")
                        }
                        if (location.isNotBlank()) fields["location"] = location.trim()
                        if (skills.isNotBlank()) fields["skills"] = skills.trim()
                        if (subject.isNotBlank()) fields["subject"] = subject.trim()
                        if (reportType.isNotBlank()) fields["reportType"] = reportType.trim()
                        if (resource.isNotBlank()) {
                            if (!resource.trim().startsWith("https://")) { localError = "Enter an HTTPS link."; return@PrimaryButton }
                            fields["resource"] = resource.trim()
                        }
                        if (due.isNotBlank()) fields["due"] = due.trim()
                    }
                    if (me?.official == true && pinned) fields["pinned"] = "1"
                } else {
                    if (place.trim().isEmpty()) { localError = "Complete the required fields."; return@PrimaryButton }
                    fields["place"] = place.trim()
                    fields["pic"] = pic
                }
                when (kind) {
                    "Events" -> {
                        val s = start
                        if (s == null || s <= System.currentTimeMillis()) { localError = "Choose a future date."; return@PrimaryButton }
                        if (end != null && end!! <= s) { localError = "End must follow start."; return@PrimaryButton }
                        fields["start"] = Instant.ofEpochMilli(s).toString()
                        if (end != null) fields["end"] = Instant.ofEpochMilli(end!!).toString()
                        fields["status"] = status
                        if (organiser.isNotEmpty()) fields["organiser"] = organiser
                        if (applicationUrl.isNotBlank()) {
                            if (!applicationUrl.trim().startsWith("https://")) { localError = "Enter an HTTPS link for the registration form."; return@PrimaryButton }
                            fields["applicationUrl"] = applicationUrl.trim()
                        }
                        if (mapUrl.isNotBlank()) {
                            if (!mapUrl.trim().startsWith("https://")) { localError = "Enter an HTTPS link for the venue map."; return@PrimaryButton }
                            fields["mapUrl"] = mapUrl.trim()
                        }
                    }
                    "Clubs" -> {
                        fields["access"] = access
                        if (meeting != null) fields["meeting"] = Instant.ofEpochMilli(meeting!!).toString()
                        if (applicationUrl.isNotBlank()) {
                            if (!applicationUrl.trim().startsWith("https://")) { localError = "Enter an HTTPS link for the recruitment form."; return@PrimaryButton }
                            fields["applicationUrl"] = applicationUrl.trim()
                        }
                        if (resourcesUrl.isNotBlank()) {
                            if (!resourcesUrl.trim().startsWith("https://")) { localError = "Enter an HTTPS link for the resource library."; return@PrimaryButton }
                            fields["resourcesUrl"] = resourcesUrl.trim()
                        }
                    }
                    "Market" -> {
                        fields["listingType"] = listingType
                        fields["marketCategory"] = tag
                        if (price.isNotBlank()) fields["price"] = price
                        if (listingType == "Selling" || listingType == "Renting") fields["condition"] = condition
                        fields["status"] = marketStatus
                        if (remove2 && photo2 == null) fields["removephoto2"] = "1"
                        if (remove3 && photo3 == null) fields["removephoto3"] = "1"
                    }
                }
                if (editing != null && kind != "Hive" && imageUri == null && pic != editing.pic.toString()) {
                    fields["coverChanged"] = "1"
                }
                val images: Map<String, Uri?> = buildMap {
                    put("image", imageUri)
                    if (kind == "Market") {
                        put("photo2", photo2)
                        put("photo3", photo3)
                    }
                }
                vm.publishPost(kind, fields, images, editing, board) {
                    when {
                        editing != null && kind == "Clubs" -> vm.back()
                        kind == "Market" -> {
                            vm.changeMarketMode("Sell")
                            vm.tab("Market")
                        }
                        kind == "Events" -> {
                            vm.eventView = if (status == "Cancelled") "Cancelled" else "Upcoming"
                            vm.tab("Events")
                        }
                        kind == "Clubs" -> vm.tab("Clubs")
                        else -> vm.tab("Hive")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            loading = vm.busy,
        )
        Spacer(Modifier.height(34.dp))
    }
}

@Composable
private fun ProductPhotoBox(
    label: String,
    picked: Uri?,
    existing: String?,
    onPick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = modifier) {
        Column(Modifier.padding(8.dp)) {
            Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(10.dp))) {
                if (picked != null) {
                    AsyncImage(model = picked, contentDescription = label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else if (!existing.isNullOrEmpty()) {
                    AsyncImage(model = existing, contentDescription = label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text(label, modifier = Modifier.align(Alignment.Center), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SoftButton(if (picked != null || existing != null) "Change" else "Add", onClick = onPick)
                if (picked != null || existing != null) {
                    SoftButton("Remove", onClick = onRemove)
                }
            }
        }
    }
}
