package com.example.meeticulous.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.*
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import com.example.meeticulous.ui.organizer.OrganizerAnnouncementsScreen
import com.example.meeticulous.ui.organizer.OrganizerDashboardScreen
import com.example.meeticulous.ui.organizer.OrganizerEventsScreen
import com.example.meeticulous.ui.organizer.OrganizerProfileScreen
import com.example.meeticulous.ui.organizer.OrganizerProgramScreen
import com.example.meeticulous.ui.organizer.CreateEventScreen
import com.example.meeticulous.ui.theme.BlushPetal
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.MidnightLagoon
import com.example.meeticulous.ui.theme.MistySky
import com.example.meeticulous.ui.theme.VanillaCream
import com.example.meeticulous.ui.user.AlertsScreen
import com.example.meeticulous.ui.user.DashboardScreen
import com.example.meeticulous.ui.user.EventPickerScreen
import com.example.meeticulous.ui.user.EventsScreen
import com.example.meeticulous.ui.user.OrganizerHomeScreen
import com.example.meeticulous.ui.user.ProfileScreen
import com.example.meeticulous.ui.user.ProgramScreen
import com.example.meeticulous.ui.user.QRScreen
import com.example.meeticulous.viewmodel.AlertsViewModel
import com.example.meeticulous.viewmodel.AuthViewModel
import com.example.meeticulous.viewmodel.EventListViewModel
import com.example.meeticulous.viewmodel.SessionState
import com.example.meeticulous.push.EventTopics
import com.example.meeticulous.push.PushNavigation
import com.example.meeticulous.push.ReminderScheduler
import com.example.meeticulous.viewmodel.ReminderViewModel
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds



// Bottom tabs. Alerts and the event screens are NOT tabs: they open from the top bar buttons.
// Organizers get the same shell with fewer tabs (no Connect).
private val attendeeTabs = listOf("Home", "Program", "Connect", "Profile")
private val organizerTabs = listOf("Home", "Program", "Profile")

// Icon for each bottom tab.
private val tabIcons: Map<String, ImageVector> = mapOf(
    "Home" to Icons.Filled.Home,
    "Program" to Icons.Filled.CalendarMonth,
    "Connect" to Icons.Filled.QrCode2,
    "Profile" to Icons.Filled.Person
)

private const val ALERTS = "Alerts"
private const val EVENTS = "Events"       // join / switch events / organizer entry points
private const val CREATE = "Create"
private const val MANAGE = "Manage"
private const val ORGANIZER = "Organizer"


private fun titleFor(route: String?, organizer: Boolean) = when (route) {
    ALERTS -> if (organizer) "Announcements" else "Alerts"
    EVENTS -> "Events"
    CREATE -> "Create event"
    MANAGE -> "Your events"
    ORGANIZER -> "Manage event"
    else -> ""
}

@Composable
fun MeeticulousApp(eventsVm: EventListViewModel, onSignOut: () -> Unit) {
    val navController = rememberNavController()
    val openAlerts by PushNavigation.openAlerts.collectAsState()
    LaunchedEffect(openAlerts) {
        if (openAlerts) {
            navController.navigate(ALERTS) { launchSingleTop = true }
            PushNavigation.consumed()
        }
    }
    val openProgram by PushNavigation.openProgram.collectAsState()
    LaunchedEffect(openProgram) {
        if (openProgram) {
            navController.navigate("Program") {
                popUpTo("Home")
                launchSingleTop = true
            }
            PushNavigation.programConsumed()
        }
    }
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val context = LocalContext.current
    var profileHasUnsavedChanges by rememberSaveable { mutableStateOf(false) }
    var showUnsavedChangesDialog by rememberSaveable { mutableStateOf(false) }
    var pendingProfileNavigation by remember { mutableStateOf<(() -> Unit)?>(null) }
    var discardProfileEdits by remember { mutableStateOf<(() -> Unit)?>(null) }
    var requestProfileSave by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun guardedNavigation(action: () -> Unit) {
        if (profileHasUnsavedChanges) {
            pendingProfileNavigation = action
            showUnsavedChangesDialog = true
        } else action()
    }

    // Which side of the app is showing: the pending sign-in choice, else the saved one.
    val pending by SessionState.pendingOrganizer.collectAsState()
    val saved by SessionState.organizerMode.collectAsState()
    val organizerSide = pending ?: saved
    val tabs = if (organizerSide) organizerTabs else attendeeTabs

    // Keyed by user id so a different account on the same phone gets fresh read/deleted state.
    val alertsVm: AlertsViewModel = viewModel(key = FirebaseAuth.getInstance().currentUser?.uid)
    val unreadAlerts by alertsVm.unreadCount.collectAsState()

    val joined by eventsVm.joined.collectAsState()
    val owned by eventsVm.owned.collectAsState()
    val collaborated by eventsVm.collaborated.collectAsState()
    val selectedEventIds by SessionState.selectedEventIds.collectAsState()
    val eventId = selectedEventIds.singleOrNull()
    val joinedLoaded by SessionState.joinedLoaded.collectAsState()
    val removedActiveEventId by SessionState.removedActiveEventId.collectAsState()
    val noEvents = joinedLoaded && joined.isEmpty()

    fun goHome() {
        navController.navigate("Home") {
            popUpTo("Home")
            launchSingleTop = true
        }
    }
    BackHandler(enabled = current == "Profile" && !showUnsavedChangesDialog) {
        guardedNavigation { goHome() }
    }
    // The Create event form shares the same guard (profileHasUnsavedChanges), so system back asks first too.
    BackHandler(enabled = current == CREATE && !showUnsavedChangesDialog) {
        guardedNavigation { navController.popBackStack() }
    }
    fun openEvents() = guardedNavigation { navController.navigate(EVENTS) { launchSingleTop = true } }

    LaunchedEffect(removedActiveEventId, current, organizerSide) {
        if (removedActiveEventId != null) {
            if (current == "Program" || current == ALERTS || (organizerSide && current == ORGANIZER)) {
                goHome()
            }
            SessionState.consumeRemovedActiveEvent()
        }
    }

    LaunchedEffect(current, eventsVm) {
        if (current == MANAGE) {
            eventsVm.refreshOwnedEvents()
            while (true) {
                delay(10.seconds)
                eventsVm.refreshOwnedEvents()
            }
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = titleFor(current, organizerSide),
                unread = if (organizerSide) 0 else unreadAlerts,
                organizer = organizerSide,
                onEvents = { openEvents() },
                onAlerts = { guardedNavigation { navController.navigate(ALERTS) { launchSingleTop = true } } },
                onBack = if (current != null && current !in tabs) ({ guardedNavigation { navController.popBackStack() } }) else null
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MidnightLagoon) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab,
                        onClick = {
                            guardedNavigation {
                                navController.navigate(tab) {
                                    popUpTo("Home")
                                    launchSingleTop = true
                                }
                            }
                        },
                        icon = { Icon(tabIcons.getValue(tab), contentDescription = tab) },
                        label = { Text(tab) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MidnightLagoon,
                            selectedTextColor = VanillaCream,
                            unselectedIconColor = MistySky,
                            unselectedTextColor = MistySky,
                            indicatorColor = BlushPetal
                        )
                    )
                }
            }
        }
    ) { padding ->
        NavHost(navController, startDestination = "Home", modifier = Modifier.padding(padding)) {
            composable("Home") {
                if (organizerSide) OrganizerDashboardScreen(
                    owned = owned,
                    collaborated = collaborated,
                    onCreate = { navController.navigate(CREATE) { launchSingleTop = true } },
                    onAnnounce = { navController.navigate(ALERTS) { launchSingleTop = true } },
                    onOpenEvent = { id ->
                        SessionState.manageEvent(id)
                        navController.navigate(ORGANIZER) { launchSingleTop = true }
                    }
                )
                else if (noEvents) NoEventPrompt(onOpenEvents = { openEvents() })
                else DashboardScreen(
                    onOpenProgram = {
                        navController.navigate("Program") {
                            popUpTo("Home")
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable("Program") {
                // Organizer: its own screen (Full Program of owned events + My Events).
                if (organizerSide) OrganizerProgramScreen(
                    owned = owned,
                    collaborated = collaborated,
                    onOpenEvent = { id ->
                        SessionState.manageEvent(id)
                        navController.navigate(ORGANIZER) { launchSingleTop = true }
                    },
                    onCreate = { navController.navigate(CREATE) { launchSingleTop = true } }
                )
                else if (joined.isEmpty()) NoEventPrompt(onOpenEvents = { openEvents() })
                else ProgramScreen()
            }
            composable("Connect") { QRScreen() }
            composable("Profile") {
                Column(Modifier.fillMaxSize().background(JournalPalette.Cream)) {
                    SideSwitchRow(organizer = organizerSide) {
                        guardedNavigation {
                            SessionState.switchOrganizerMode(context, !organizerSide)
                            goHome() // the tabs change, so start from Home
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        if (organizerSide) OrganizerProfileScreen(
                            onSignOut = onSignOut,
                            onDirtyChange = { profileHasUnsavedChanges = it },
                            onRegisterDiscardAction = { discardProfileEdits = it },
                            onRegisterSaveAction = { requestProfileSave = it }
                        ) else ProfileScreen(
                            onSignOut = onSignOut,
                            onDirtyChange = { profileHasUnsavedChanges = it },
                            onRegisterDiscardAction = { discardProfileEdits = it },
                            onRegisterSaveAction = { requestProfileSave = it }
                        )
                    }
                }
            }

            composable(ALERTS) {
                if (organizerSide) OrganizerAnnouncementsScreen(owned = owned)
                else AlertsScreen(alertsVm)
            }

            composable(EVENTS) {
                if (organizerSide) OrganizerEventsScreen(
                    onCreate = { navController.navigate(CREATE) { launchSingleTop = true } },
                    onManage = { navController.navigate(MANAGE) { launchSingleTop = true } },
                    onJoinedAsOrganizer = { id ->
                        SessionState.manageEvent(id)
                        navController.navigate(ORGANIZER) { launchSingleTop = true }
                    }
                )
                else EventsScreen(
                    joined = joined,
                    currentEventId = eventId,
                    onOpenEvent = { id ->
                        SessionState.selectEvent(id)
                        goHome()
                    },
                    onShowAll = { SessionState.showAll(); goHome() },
                    onJoined = { SessionState.showAll(); goHome() },
                    onLeaveEvent = { id, onResult ->
                        eventsVm.leaveJoinedEvent(id) { error ->
                            if (error == null) {
                                SessionState.showAll()
                                goHome()
                            }
                            onResult(error)
                        }
                    }
                )
            }
            composable(CREATE) {
                CreateEventScreen(
                    onDirtyChange = { profileHasUnsavedChanges = it },
                    onCreated = { id ->
                        eventsVm.refreshOwnedEvent(id)
                        SessionState.manageEvent(id) // the code card follows this event
                        navController.navigate(ORGANIZER) {
                            popUpTo(CREATE) { inclusive = true } // Back from there returns to Events
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(MANAGE) {
                EventPickerScreen(
                    events = owned,
                    collaboratedEvents = collaborated,
                    emptyText = "You haven't created or joined any events yet.",
                    onSelect = { id ->
                        eventsVm.validateEventForManagement(id) { canManage ->
                            if (canManage) {
                                SessionState.manageEvent(id)
                                navController.navigate(ORGANIZER) { launchSingleTop = true }
                            }
                        }
                    },
                    onSelectCollaborated = { id ->
                        eventsVm.validateEventForManagement(id) { canManage ->
                            if (canManage) {
                                SessionState.manageEvent(id)
                                navController.navigate(ORGANIZER) { launchSingleTop = true }
                            }
                        }
                    },
                    onLeaveCollaborated = { id, onResult ->
                        eventsVm.leaveCollaboratedEvent(id, onResult)
                    }
                )
            }
            composable(ORGANIZER) { OrganizerHomeScreen() }
        }
    }
    if (showUnsavedChangesDialog) {
        AlertDialog(
            onDismissRequest = { // tap outside / back = stay on the profile
                showUnsavedChangesDialog = false
                pendingProfileNavigation = null
            },
            containerColor = JournalPalette.Cream,
            title = {
                Text(
                    if (current == CREATE) "Discard this event?" else "Unsaved changes",
                    color = JournalPalette.Title,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    if (current == CREATE) "This event hasn't been created yet. Leaving now will lose what you entered."
                    else "Save your profile changes before leaving this page, or discard them.",
                    color = JournalPalette.InkSoft
                )
            },
            dismissButton = {
                TextButton(onClick = {
                    if (current != CREATE) discardProfileEdits?.invoke()
                    profileHasUnsavedChanges = false
                    showUnsavedChangesDialog = false
                    val continueNavigation = pendingProfileNavigation
                    pendingProfileNavigation = null
                    continueNavigation?.invoke()
                }) {
                    Text("Discard", color = JournalPalette.Accent, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    // Stay on the page. On the profile, also open its normal "save changes?" confirmation.
                    showUnsavedChangesDialog = false
                    pendingProfileNavigation = null
                    if (current != CREATE) requestProfileSave?.invoke()
                }) {
                    Text(
                        if (current == CREATE) "Keep editing" else "Save",
                        color = JournalPalette.Title,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }
}

/** Shown on Home/Program when the user has not joined or opened an event yet. */
@Composable
private fun NoEventPrompt(onOpenEvents: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "No event yet",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = JournalPalette.Title
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Join an event with the code from your organizer to see its program and alerts.",
            color = JournalPalette.InkSoft,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onOpenEvents) { Text("Join an event") }
    }
}

/**
 * Slim themed top bar. Tabs: brand on the left, events button + alerts bell on the right.
 * Sub-screens (Alerts, Events, ...): back arrow and a centered title.
 */
@Composable
private fun AppTopBar(
    title: String,
    unread: Int,
    organizer: Boolean,
    onEvents: () -> Unit,
    onAlerts: () -> Unit,
    onBack: (() -> Unit)?
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(JournalPalette.Cream)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (onBack != null) {
            BarButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = JournalPalette.Title)
            Box(Modifier.size(48.dp)) // balances the back button so the title stays centered
        } else {
            Text(
                "Meeticulous",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = JournalPalette.Title,
                modifier = Modifier.padding(start = 8.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                BarButton(
                    Icons.Default.DateRange,
                    if (organizer) "Events: create or manage" else "Events: join or switch",
                    onEvents
                )
                Box {
                    BarButton(
                        if (organizer) Icons.Filled.Campaign else Icons.Default.Notifications,
                        when {
                            organizer -> "Open announcements"
                            unread > 0 -> "Open alerts, $unread unread"
                            else -> "Open alerts"
                        },
                        onAlerts
                    )
                    if (unread > 0) {
                        Text(
                            if (unread > 9) "9+" else "$unread",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 2.dp, end = 2.dp)
                                .clip(CircleShape)
                                .background(JournalPalette.Accent)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Top of the Profile tab: shows which side is active and switches without signing out. */
@Composable
private fun SideSwitchRow(organizer: Boolean, onSwitch: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            "Viewing as ${if (organizer) "organizer" else "attendee"}",
            color = JournalPalette.InkSoft,
            style = MaterialTheme.typography.bodyMedium
        )
        OutlinedButton(
            onClick = onSwitch,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = JournalPalette.Title),
            border = BorderStroke(1.dp, JournalPalette.Title)
        ) { Text("Switch to ${if (organizer) "attendee" else "organizer"}", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun BarButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = description, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(JournalPalette.Rose.soft)
                .border(1.dp, JournalPalette.Rose.deep, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = description, tint = JournalPalette.Title, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun MeeticulousRoot(vm: AuthViewModel = viewModel()) {
    val context = LocalContext.current
    val user by vm.user.collectAsState()
    val verified by vm.isEmailVerified.collectAsState()
    val current = user

    when {
        current == null -> {
            LaunchedEffect(Unit) { SessionState.reset() }
            SignInScreen(vm)
        }
        !verified -> VerifyEmailScreen(vm)
        else -> SignedInFlow(uid = current.uid, onSignOut = { EventTopics.clearAll(); ReminderScheduler.cancelAll(context); vm.signOut() })
    }
}

/** Signed-in users go straight to the tabs; the organizer side is the same shell with its own content. */
@Composable
private fun SignedInFlow(
    uid: String,
    onSignOut: () -> Unit,
    eventsVm: EventListViewModel = viewModel()
) {
    val context = LocalContext.current
    val joined by SessionState.joined.collectAsState()
    val reminderVm: ReminderViewModel = viewModel()
    val joinedLoaded by SessionState.joinedLoaded.collectAsState()
    var profileHasUnsavedChanges by rememberSaveable { mutableStateOf(false) }
    var showUnsavedChangesDialog by rememberSaveable { mutableStateOf(false) }
    var pendingProfileNavigation by remember { mutableStateOf<(() -> Unit)?>(null) }
    var discardProfileEdits by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun guardedNavigation(action: () -> Unit) {
        if (profileHasUnsavedChanges) {
            pendingProfileNavigation = action
            showUnsavedChangesDialog = true
        } else action()
    }
    RequestNotificationPermission()

    LaunchedEffect(joined) { joined.forEach { EventTopics.subscribe(it.eventId) } }

    DisposableEffect(uid) {
        eventsVm.start()
        onDispose { eventsVm.stop() }
    }

    DisposableEffect(uid) {
        reminderVm.start()
        onDispose { reminderVm.stop() }
    }


    LaunchedEffect(joined, joinedLoaded) {
        if (joinedLoaded) reminderVm.setJoinedEvents(joined.map { it.eventId }.toSet())
    }

    LaunchedEffect(uid) { SessionState.commitOrganizerMode(context) }

    MeeticulousApp(eventsVm = eventsVm, onSignOut = onSignOut)
}

@Composable
private fun RequestNotificationPermission() {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}