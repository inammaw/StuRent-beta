package com.cambuzz.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Store
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import com.cambuzz.app.AppViewModel
import com.cambuzz.app.Route

@Composable
fun CamBuzzRoot(vm: AppViewModel) {
    val owner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.onNotificationPermission(granted)
    }
    LaunchedEffect(vm.phase, vm.notificationsAsked) {
        if (vm.phase == "main" && !vm.notificationsAsked) {
            vm.markNotificationsAsked()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                vm.startAlertServiceIfNeeded()
            }
        }
    }
    DisposableEffect(owner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.onForeground()
                Lifecycle.Event.ON_STOP -> vm.onBackground()
                else -> {}
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    // Match the phone status and navigation bar icons to the app theme.
    val view = LocalView.current
    val dark = isDarkTheme(vm.theme)
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    CamBuzzTheme(vm.theme) {
        when {
            vm.phase == "loading" -> LoadingScreen()
            vm.phase == "welcome" -> WelcomeScreen(vm)
            vm.phase == "registration" && vm.route == Route.Platform -> PlatformScreen(vm)
            vm.phase == "registration" -> AdmissionScreen(vm)
            else -> MainShell(vm)
        }
    }
}

@Composable
fun MainShell(vm: AppViewModel) {
    val state = vm.state
    if (state == null) {
        LoadingScreen()
        return
    }
    BackHandler(enabled = vm.stack.isNotEmpty()) { vm.back() }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar(vm) },
        bottomBar = { if (vm.route !is Route.Chat) AppBottomBar(vm) },
    ) { padding ->
        // Keep the chat input above the keyboard when it opens.
        Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
            if (vm.syncWarning != null) SyncBanner(vm.syncWarning ?: "", onRetry = { vm.manualRefresh() })
            if (vm.error != null) ErrorBanner(vm.error ?: "", onDismiss = { vm.clearError() })
            if (vm.notice != null) NoticeBanner(vm.notice ?: "", onDismiss = { vm.clearNotice() })
            if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Yellow, trackColor = MaterialTheme.colorScheme.surfaceVariant)
            Box(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = vm.route,
                    transitionSpec = {
                        val from = tabIndex(initialState)
                        val to = tabIndex(targetState)
                        if (from >= 0 && to >= 0 && from != to) {
                            val dir = if (to > from) 1 else -1
                            (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { full -> dir * full / 5 } + fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { full -> -dir * full / 5 } + fadeOut(tween(150)))
                        } else {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                        }
                    },
                    label = "route",
                ) { r ->
                    when (r) {
                        is Route.Tab -> when (r.page) {
                            "Feed" -> FeedScreen(vm)
                            "Events" -> EventsScreen(vm)
                            "Clubs" -> ClubsScreen(vm)
                            "Market" -> MarketScreen(vm)
                            "Inbox" -> InboxScreen(vm)
                            "Saved" -> SavedScreen(vm)
                            else -> HiveHomeScreen(vm)
                        }
                        is Route.PostDetail -> PostDetailScreen(vm, r.id)
                        is Route.ClubPage -> ClubScreen(vm, r.id)
                        is Route.Profile -> ProfileScreen(vm, r.id)
                        is Route.Chat -> ChatScreen(vm, r.peer, r.room)
                        is Route.Compose -> ComposeScreen(vm, r.kind, r.board, r.editing)
                        is Route.Desk -> DeskScreen(vm, r.tab)
                        Route.EditProfile -> EditProfileScreen(vm)
                        Route.Settings -> SettingsScreen(vm)
                        Route.Alerts -> AlertsScreen(vm)
                        Route.ChangePassword -> ChangePasswordScreen(vm)
                        Route.Admin -> AdminScreen(vm)
                        Route.Platform -> PlatformScreen(vm)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppTopBar(vm: AppViewModel) {
    val state = vm.state ?: return
    val me = state.person(state.me)
    val unseenMessages = state.messages.count { it.recipient == state.me && !it.seen }
    val rootTab = vm.route as? Route.Tab
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp, tonalElevation = 0.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (rootTab != null) {
                BrandMark(modifier = Modifier.padding(start = 6.dp))
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { vm.go(Route.Desk("")) }) { Icon(Icons.Default.Search, "Search campus") }
                IconButton(onClick = { vm.go(Route.Alerts) }) {
                    if (vm.badges && unseenMessages > 0) {
                        BadgedBox(badge = { Badge(containerColor = MaterialTheme.colorScheme.error) { Text("$unseenMessages") } }) {
                            Icon(Icons.Default.Notifications, "Notifications")
                        }
                    } else {
                        Icon(Icons.Default.Notifications, "Notifications")
                    }
                }
                IconButton(onClick = { vm.openProfile(state.me) }) { Avatar(me, 32.dp) }
            } else {
                IconButton(onClick = { if (!vm.back()) vm.tab("Hive") }) { Icon(Icons.Default.ArrowBack, "Back") }
                Text(routeTitle(vm), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            }
        }
    }
}

private fun routeTitle(vm: AppViewModel): String {
    val state = vm.state
    return when (val r = vm.route) {
        is Route.PostDetail -> state?.posts?.firstOrNull { it.id == r.id }?.title ?: "Post"
        is Route.ClubPage -> state?.posts?.firstOrNull { it.id == r.id }?.title ?: "Club"
        is Route.Profile -> state?.person(r.id)?.name ?: "Profile"
        is Route.Chat -> if (r.room != null) state?.posts?.firstOrNull { it.id == r.room }?.title ?: "Club chat" else state?.person(r.peer)?.name ?: "Messages"
        is Route.Compose -> when (r.kind) {
            "Events" -> if (r.editing != null) "Edit event" else "Add event"
            "Clubs" -> if (r.editing != null) "Edit club" else "Start club"
            "Market" -> if (r.editing != null) "Edit listing" else "List item"
            else -> if (r.editing != null) "Edit post" else "Create post"
        }
        is Route.Desk -> r.tab.ifEmpty { "Campus desk" }
        Route.EditProfile -> "Edit profile"
        Route.Settings -> "Settings"
        Route.Alerts -> "Notifications"
        Route.ChangePassword -> "Set password"
        Route.Admin -> "Campus admin"
        Route.Platform -> "Main admin"
        is Route.Tab -> "CamBuzz"
    }
}

@Composable
private fun AppBottomBar(vm: AppViewModel) {
    val state = vm.state ?: return
    val unread = state.messages.count { it.recipient == state.me && !it.seen }
    val currentPage = when (val r = vm.route) {
        is Route.Tab -> r.page
        is Route.Chat -> "Inbox"
        else -> ""
    }
    val items = listOf(
        Triple("Hive", "My Hive", Icons.Default.Home),
        Triple("Events", "Events", Icons.Default.Event),
        Triple("Clubs", "Clubs", Icons.Default.Groups),
        Triple("Market", "Marketplace", Icons.Default.Store),
        Triple("Inbox", "Messages", Icons.Default.MailOutline),
    )
    // Floating pill bar, like the new Instagram navigation bar.
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp)) {
        Surface(
            shape = RoundedCornerShape(34.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp)) {
                val count = items.size
                val slot = maxWidth / count
                val pillWidth = 48.dp
                val selectedIndex = items.indexOfFirst { it.first == currentPage }.let { if (it < 0) 0 else it }
                // The yellow pill slides to the selected tab.
                val pillX by animateDpAsState(
                    targetValue = slot * selectedIndex + (slot - pillWidth) / 2,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    label = "navPillX",
                )
                Box(
                    Modifier.offset(x = pillX, y = 3.dp).size(pillWidth, 31.dp)
                        .clip(RoundedCornerShape(999.dp)).background(YellowSoft),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    items.forEach { (page, label, icon) ->
                        val selected = currentPage == page
                        val tint by animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "navTint")
                        Column(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { vm.tab(page) }
                                .padding(vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.height(31.dp), contentAlignment = Alignment.Center) {
                                if (page == "Inbox" && vm.badges && unread > 0) {
                                    BadgedBox(badge = { Badge(containerColor = MaterialTheme.colorScheme.error) { Text("$unread") } }) {
                                        Icon(icon, label, Modifier.size(21.dp), tint = navTint(tint, selected))
                                    }
                                } else {
                                    Icon(icon, label, Modifier.size(21.dp), tint = navTint(tint, selected))
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                                color = navTint(tint, selected),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val TabOrder = listOf("Hive", "Events", "Clubs", "Market", "Inbox")

private fun tabIndex(r: Route): Int = when {
    r is Route.Tab && (r.page == "Feed" || r.page == "Saved") -> 0
    r is Route.Tab -> TabOrder.indexOf(r.page)
    else -> -1
}

@Composable
private fun navTint(amount: Float, selected: Boolean) = androidx.compose.ui.graphics.lerp(
    MaterialTheme.colorScheme.onSurfaceVariant,
    MaterialTheme.colorScheme.onSurface,
    amount,
)
