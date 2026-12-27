package com.cambuzz.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Store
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.AsyncImage
import com.cambuzz.app.AppViewModel
import com.cambuzz.app.Route
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AppDialog(onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 28.dp).enterAnimation(250),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                content = content,
            )
        }
    }
}

@Composable
fun DialogHeader(title: String, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Close") }
    }
}

@Composable
fun CollegeRequestDialog(vm: AppViewModel, onClose: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var site by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    AppDialog(onClose = onClose) {
        if (submitted) {
            DialogHeader("Request a college", onClose)
            Text("Request received. The main administrator reviews new colleges. Duplicate requests are grouped.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Text("Check the college list during registration once your campus has an active administrator.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(14.dp))
            PrimaryButton("Done", onClick = onClose, modifier = Modifier.fillMaxWidth())
        } else {
            DialogHeader("Request a college", onClose)
            Text("Can’t find your college? Send its official details for review. No student ID is needed here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            AppTextField("College name", name, { name = it }, Modifier.fillMaxWidth(), maxLength = 140)
            Spacer(Modifier.height(10.dp))
            AppTextField("City or campus", city, { city = it }, Modifier.fillMaxWidth(), maxLength = 80)
            Spacer(Modifier.height(10.dp))
            AppTextField("Official college website", site, { site = it }, Modifier.fillMaxWidth(), placeholder = "https://college.edu", maxLength = 240, keyboardType = KeyboardType.Uri)
            Spacer(Modifier.height(10.dp))
            AppTextField("Your contact email", email, { email = it }, Modifier.fillMaxWidth(), maxLength = 254, keyboardType = KeyboardType.Email)
            Spacer(Modifier.height(8.dp))
            Text("Only the main administrator can review these details. One request per email per hour.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                "Submit request",
                onClick = {
                    vm.launchApp {
                        vm.clearError()
                        if (name.trim().length < 3 || city.trim().length < 2 || !site.trim().startsWith("https://") || !email.contains("@")) {
                            vm.feedback = "Check your college details and official website, then try again."
                            return@launchApp
                        }
                        vm.requestCollege(
                            mapOf(
                                "college_name" to name.trim(),
                                "city_name" to city.trim(),
                                "site" to site.trim(),
                                "email" to email.trim(),
                            )
                        )
                        if (vm.error == null) submitted = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                loading = vm.busy,
            )
            if (vm.error != null) {
                Spacer(Modifier.height(8.dp))
                Text(vm.error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun AdmissionScreen(vm: AppViewModel) {
    val application = vm.admission
    var collegeId by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var roll by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var semester by remember { mutableStateOf("") }
    var invite by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var collegeRequest by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf("") }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) imageUri = uri }

    val yearOptions = (1..4).map { it.toString() to "Year $it" }
    val semestersForYear = when (year) {
        "1" -> listOf(1, 2)
        "2" -> listOf(3, 4)
        "3" -> listOf(5, 6)
        "4" -> listOf(7, 8)
        else -> listOf(1, 2, 3, 4, 5, 6, 7, 8)
    }
    val semesterOptions = semestersForYear.map { it.toString() to "Semester $it" }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            BrandMark()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (vm.canManage) SoftButton("Main admin", onClick = { vm.go(Route.Platform) }, enabled = !vm.busy)
                SoftButton("Sign out", onClick = { vm.logoutNow() }, enabled = !vm.busy)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (vm.busy && vm.phase == "loading") {
            Box(Modifier.fillMaxWidth().padding(top = 30.dp), contentAlignment = Alignment.Center) {
                LoadingScreen("Checking your campus access…")
            }
        }
        if (application != null) {
            Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column {
                    Column(Modifier.fillMaxWidth().background(YellowSoft).padding(horizontal = 20.dp, vertical = 20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.School, null, modifier = Modifier.size(16.dp), tint = Ink)
                            Spacer(Modifier.width(6.dp))
                            Text("Student verification", style = MaterialTheme.typography.labelMedium, color = Ink)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            when (application.status) {
                                "suspended" -> "Campus suspended"
                                "pending" -> "Awaiting approval"
                                else -> "Join your college"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = Ink,
                        )
                    }
                    Column(Modifier.padding(18.dp)) {
                        when {
                            application.status == "suspended" -> {
                                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("Access to your college is temporarily suspended. Contact your campus administrator.", style = MaterialTheme.typography.bodyMedium)
                                        Spacer(Modifier.height(10.dp))
                                        SoftButton("Check status", onClick = { vm.checkApplication() }, enabled = !vm.busy)
                                    }
                                }
                            }
                            application.status == "pending" -> {
                                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("Application submitted", style = MaterialTheme.typography.titleLarge)
                                        Spacer(Modifier.height(6.dp))
                                        val collegeName = application.collegeName
                                            ?: application.colleges.firstOrNull { it.id == application.college }?.name
                                            ?: "your college"
                                        Text("An administrator at $collegeName will review your ID. Your hive opens after approval.", style = MaterialTheme.typography.bodyMedium)
                                        Spacer(Modifier.height(12.dp))
                                        PrimaryButton("Check status", onClick = { vm.checkApplication() }, enabled = !vm.busy, loading = vm.busy)
                                    }
                                }
                            }
                            application.colleges.isEmpty() -> {
                                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("No colleges are accepting registrations right now.", style = MaterialTheme.typography.bodyMedium)
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SoftButton("Request a college", onClick = { collegeRequest = true })
                                            SoftButton("Refresh", onClick = { vm.checkApplication() })
                                        }
                                    }
                                }
                            }
                            else -> {
                                if (application.status == "rejected") {
                                    Text("Your application was declined. Check your details and submit a clear student ID to apply again.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                                    Spacer(Modifier.height(10.dp))
                                }
                                SelectField(
                                    "College",
                                    collegeId,
                                    application.colleges.map { it.id to (it.name + (if (!it.city.isNullOrEmpty()) " · ${it.city}" else "")) },
                                    { collegeId = it },
                                    Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text("Your application goes only to this college. Your campus opens after approval.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = { collegeRequest = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 4.dp)) {
                                    Text("Can’t find it? Request a college")
                                }
                                Spacer(Modifier.height(8.dp))
                                AppTextField("Full name", name, { name = it }, Modifier.fillMaxWidth(), placeholder = "As shown on your ID", maxLength = 80)
                                Spacer(Modifier.height(10.dp))
                                AppTextField("Username", username, { username = it }, Modifier.fillMaxWidth(), placeholder = "e.g. anu_24", maxLength = 24)
                                Spacer(Modifier.height(10.dp))
                                AppTextField("Roll number", roll, { roll = it }, Modifier.fillMaxWidth(), maxLength = 40)
                                Spacer(Modifier.height(10.dp))
                                AppTextField("Department", department, { department = it }, Modifier.fillMaxWidth(), maxLength = 100)
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SelectField("Year", year, yearOptions, { y ->
                                        year = y
                                        val allowed = when (y) {
                                            "1" -> listOf("1", "2")
                                            "2" -> listOf("3", "4")
                                            "3" -> listOf("5", "6")
                                            else -> listOf("7", "8")
                                        }
                                        if (semester !in allowed) semester = ""
                                    }, Modifier.weight(1f))
                                    SelectField("Semester", semester, semesterOptions, { semester = it }, Modifier.weight(1f), enabled = year.isNotEmpty())
                                }
                                Spacer(Modifier.height(10.dp))
                                AppTextField("Invite code (optional)", invite, { invite = it }, Modifier.fillMaxWidth(), placeholder = "Leave blank if you don’t have one", maxLength = 100)
                                Spacer(Modifier.height(12.dp))
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { pickImage.launch("image/*") },
                                ) {
                                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (imageUri != null) {
                                            AsyncImage(model = imageUri, contentDescription = "ID preview", contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)))
                                        } else {
                                            Icon(Icons.Default.PhotoCamera, null, modifier = Modifier.size(28.dp))
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(if (imageUri != null) "Change student ID photo" else "Add student ID photo", style = MaterialTheme.typography.titleSmall)
                                            Text("JPEG, PNG or WebP · Up to 8 MB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Only your college administrators can review your ID. The photo is removed after their decision. Your department, year and semester appear on your campus profile. Your roll number stays private after approval. Classmates can find you by name or @username once approved.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(14.dp))
                                if (localError.isNotEmpty()) {
                                    Text(localError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(8.dp))
                                }
                                PrimaryButton(
                                    if (vm.busy) "Submitting…" else "Submit for approval",
                                    onClick = {
                                        localError = ""
                                        if (collegeId.isEmpty()) { localError = "Choose your college."; return@PrimaryButton }
                                        if (name.trim().isEmpty()) { localError = "Enter your full name."; return@PrimaryButton }
                                        if (!Regex("[A-Za-z][A-Za-z0-9_]{2,23}").matches(username.trim())) { localError = "Start with a letter. Use 3–24 letters, digits or underscores."; return@PrimaryButton }
                                        if (roll.trim().isEmpty()) { localError = "Enter your roll number."; return@PrimaryButton }
                                        if (department.trim().isEmpty()) { localError = "Enter your department."; return@PrimaryButton }
                                        if (year.isEmpty() || semester.isEmpty()) { localError = "Choose a matching year and semester."; return@PrimaryButton }
                                        if (imageUri == null) { localError = "Choose a student ID photo."; return@PrimaryButton }
                                        vm.launchApp {
                                            vm.submitApplication(
                                                mapOf(
                                                    "name" to name.trim(),
                                                    "roll" to roll.trim(),
                                                    "department" to department.trim(),
                                                    "year" to year,
                                                    "semester" to semester,
                                                    "college" to collegeId,
                                                    "username" to username.trim(),
                                                    "invite" to invite.trim(),
                                                ),
                                                imageUri,
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    loading = vm.busy,
                                )
                            }
                        }
                        if (vm.error != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(vm.error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }

    if (collegeRequest) CollegeRequestDialog(vm, onClose = { collegeRequest = false })
    BackHandler { vm.logoutNow() }
}
