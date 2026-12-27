package com.cambuzz.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cambuzz.app.AppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Welcome page laid out like the web .welcome card: copy and action buttons,
 * the bee art in a warm yellow panel, and the three feature names below.
 */
@Composable
fun WelcomeScreen(vm: AppViewModel) {
    var dialog by remember { mutableStateOf<String?>(null) }
    var collegeRequest by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 20.dp)) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp)) {
                        BrandMark()
                        Spacer(Modifier.height(18.dp))
                        Text("Find your", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text("campus hive.", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Make plans, meet people, and find what you need for college.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(24.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            PrimaryButton(
                                "Sign in",
                                onClick = { vm.clearError(); vm.feedback = ""; dialog = "login" },
                                modifier = Modifier.weight(0.85f).height(48.dp),
                            )
                            SoftButton(
                                "Create account",
                                onClick = { vm.clearError(); vm.feedback = ""; dialog = "register" },
                                modifier = Modifier.weight(1.15f).height(48.dp),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        CollegeLink(onClick = { collegeRequest = true })
                        if (vm.api.signedIn) {
                            Spacer(Modifier.height(4.dp))
                            SoftButton("Try again", onClick = { vm.retryConnect() }, modifier = Modifier.fillMaxWidth().height(46.dp), enabled = !vm.busy)
                        }
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth().height(235.dp).clip(RoundedCornerShape(22.dp))
                            .background(Brush.radialGradient(listOf(Color(0xFFFFF0A7), Color(0xFFFFE272)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        BeeImage(Modifier.fillMaxSize().padding(8.dp))
                    }
                }
            }
            if (vm.error != null) {
                Spacer(Modifier.height(10.dp))
                AuthErrorBox(vm.error ?: "")
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FeaturePill(Icons.Default.Event, "Campus events")
                FeaturePill(Icons.Default.Groups, "Student clubs")
                FeaturePill(Icons.Default.Store, "Marketplace")
            }
        }
    }

    if (dialog != null) {
        AuthDialog(
            vm,
            dialog ?: "login",
            onChange = { dialog = it },
            onClose = { dialog = null },
            onCollegeRequest = { dialog = null; collegeRequest = true },
        )
    }
    if (collegeRequest) {
        CollegeRequestDialog(vm, onClose = { collegeRequest = false })
    }
}

@Composable
private fun FeaturePill(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(7.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun CollegeLink(onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)) {
        Icon(Icons.Default.School, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.width(6.dp))
        Text("Request a college", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.tertiary)
    }
}

/** Web .auth-art: yellow panel with the CamBuzz word mark and bee. */
@Composable
private fun AuthArt() {
    Box(Modifier.fillMaxWidth().background(YellowSoft).padding(horizontal = 20.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("CamBuzz", fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineMedium, color = Ink, letterSpacing = (-1.2).sp, modifier = Modifier.padding(start = 4.dp))
            BeeImage(Modifier.height(96.dp).width(150.dp))
        }
    }
}

@Composable
private fun AuthErrorBox(text: String) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Text(text, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Sign-in and sign-up dialog built like the web .auth-dialog: art banner on top,
 * heading with close button, labelled fields, dark ink primary button, soft
 * Google button, and the create/sign-in switch link.
 */
@Composable
private fun AuthDialog(
    vm: AppViewModel,
    mode: String,
    onChange: (String) -> Unit,
    onClose: () -> Unit,
    onCollegeRequest: () -> Unit,
) {
    val context = LocalContext.current
    var email by remember(mode) { mutableStateOf(vm.pendingEmail.ifEmpty { "" }) }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var resendAt by remember { mutableStateOf(0L) }
    var secondsLeft by remember { mutableStateOf(0) }
    var localInfo by remember { mutableStateOf("") }
    var origin by remember { mutableStateOf("login") }

    LaunchedEffect(resendAt) {
        while (resendAt > System.currentTimeMillis()) {
            secondsLeft = ((resendAt - System.currentTimeMillis() + 999) / 1000).toInt()
            delay(500)
        }
        secondsLeft = 0
    }

    val title = when (mode) {
        "otp-verify" -> "Check your email"
        "register" -> "Create account"
        "forgot" -> "Reset password"
        else -> "Sign in"
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).enterAnimation(220),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (mode != "forgot") AuthArt()
                Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Close") }
                    }

                    when (mode) {
                        "register" -> {
                            AppTextField("Email", email, { email = it }, Modifier.fillMaxWidth(), keyboardType = KeyboardType.Email, maxLength = 254)
                            Spacer(Modifier.height(12.dp))
                            AppTextField("Password", password, { password = it }, Modifier.fillMaxWidth(), password = true, maxLength = 72)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Use at least 12 characters. We’ll send a code to verify your email.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(12.dp))
                            AppTextField("Confirm password", confirm, { confirm = it }, Modifier.fillMaxWidth(), password = true, maxLength = 72)
                            Spacer(Modifier.height(16.dp))
                            PrimaryButton(
                                "Send verification code",
                                onClick = {
                                    vm.launchApp {
                                        vm.clearError()
                                        val needsCode = vm.signUpAccount(email, password, confirm)
                                        if (needsCode && vm.error == null) {
                                            email = vm.pendingEmail
                                            origin = "register"
                                            resendAt = System.currentTimeMillis() + 60000
                                            onChange("otp-verify")
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                loading = vm.busy,
                            )
                            AuthExtras(vm, context, onCollegeRequest)
                            TextButton(onClick = { vm.clearError(); onChange("login") }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                Text("Already registered? Sign in", fontWeight = FontWeight.Bold)
                            }
                        }

                        "otp-verify" -> {
                            Text(
                                buildAnnotatedString {
                                    append("Enter the one-time code sent to ")
                                    withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)) {
                                        append(vm.pendingEmail.ifEmpty { email })
                                    }
                                    append(".")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(14.dp))
                            AppTextField(
                                "Email code",
                                token,
                                { v -> token = v.filter { it.isDigit() } },
                                Modifier.fillMaxWidth(),
                                placeholder = "••••••",
                                keyboardType = KeyboardType.NumberPassword,
                                maxLength = 10,
                            )
                            Spacer(Modifier.height(16.dp))
                            PrimaryButton(
                                "Verify code",
                                onClick = { vm.launchApp { vm.verifyEmailCode(vm.pendingEmail.ifEmpty { email }, token) } },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                loading = vm.busy && vm.phase == "loading",
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                SoftButton(
                                    if (secondsLeft > 0) "Resend in ${secondsLeft}s" else "Resend code",
                                    onClick = {
                                        vm.launchApp {
                                            vm.clearError()
                                            vm.resendEmailCode()
                                            if (vm.error == null) {
                                                resendAt = System.currentTimeMillis() + 60000
                                                localInfo = "New code requested. Use the latest email."
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = secondsLeft == 0 && !vm.busy,
                                )
                                TextButton(
                                    onClick = { vm.clearError(); localInfo = ""; onChange(origin) },
                                    enabled = !vm.busy,
                                    modifier = Modifier.weight(1f),
                                ) { Text("Change email", fontWeight = FontWeight.Bold) }
                            }
                            if (localInfo.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text(localInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "The email can take a minute. Check spam too.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        "forgot" -> {
                            Text(
                                "We email you a link to set a new password. Open the link in a browser, then sign in here with the new password.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(12.dp))
                            AppTextField("Email", email, { email = it }, Modifier.fillMaxWidth(), keyboardType = KeyboardType.Email, maxLength = 254)
                            Spacer(Modifier.height(16.dp))
                            PrimaryButton(
                                "Send reset link",
                                onClick = { vm.launchApp { vm.clearError(); vm.recoverPassword(email) } },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                loading = vm.busy,
                            )
                            if (vm.feedback.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(vm.feedback, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                            }
                            TextButton(onClick = { vm.clearError(); onChange("login") }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                Text("Back to sign in", fontWeight = FontWeight.Bold)
                            }
                        }

                        else -> {
                            AppTextField("Email", email, { email = it }, Modifier.fillMaxWidth(), keyboardType = KeyboardType.Email, maxLength = 254)
                            Spacer(Modifier.height(12.dp))
                            AppTextField("Password", password, { password = it }, Modifier.fillMaxWidth(), password = true, maxLength = 72)
                            TextButton(
                                onClick = { vm.clearError(); onChange("forgot") },
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                                modifier = Modifier.align(Alignment.End),
                            ) { Text("Forgot password?", fontWeight = FontWeight.SemiBold) }
                            Spacer(Modifier.height(4.dp))
                            PrimaryButton(
                                if (vm.busy) "Please wait…" else "Sign in",
                                onClick = { vm.launchApp { vm.signInPassword(email, password) } },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                loading = vm.busy,
                            )
                            Spacer(Modifier.height(10.dp))
                            SoftButton(
                                "Email me a code",
                                onClick = {
                                    vm.launchApp {
                                        vm.clearError()
                                        vm.requestLoginCode(email)
                                        if (vm.error == null) {
                                            email = vm.pendingEmail
                                            origin = "login"
                                            resendAt = System.currentTimeMillis() + 60000
                                            onChange("otp-verify")
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !vm.busy,
                            )
                            AuthExtras(vm, context, onCollegeRequest)
                            TextButton(onClick = { vm.clearError(); onChange("register") }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                Text("Create an account", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (vm.error != null) {
                        Spacer(Modifier.height(12.dp))
                        AuthErrorBox(vm.error ?: "")
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.AuthExtras(vm: AppViewModel, context: android.content.Context, onCollegeRequest: () -> Unit) {
    Spacer(Modifier.height(6.dp))
    CollegeLink(onClick = onCollegeRequest)
    if (vm.googleAvailable) {
        Spacer(Modifier.height(4.dp))
        GoogleButton(
            onClick = { vm.clearError(); openAuthTab(context, vm.googleSignInUrl()) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !vm.busy,
        )
    }
    Spacer(Modifier.height(4.dp))
}
