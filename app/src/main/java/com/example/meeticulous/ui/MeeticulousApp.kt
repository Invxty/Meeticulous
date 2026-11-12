package com.example.meeticulous.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.user.AlertsScreen
import com.example.meeticulous.ui.user.DashboardScreen
import com.example.meeticulous.ui.user.ProfileScreen
import com.example.meeticulous.ui.user.ProgramScreen
import com.example.meeticulous.ui.user.QRScreen
import com.example.meeticulous.viewmodel.AlertsViewModel
import com.example.meeticulous.viewmodel.AuthViewModel

// Alerts is no longer a bottom tab: it opens from the bell in the top bar.
private val tabs = listOf("Home", "Program", "Connect", "Profile")
private const val ALERTS = "Alerts"

@Composable
fun MeeticulousApp(onSignOut: () -> Unit) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val alertsVm: AlertsViewModel = viewModel()
    val unreadAlerts by alertsVm.unreadCount.collectAsState()

    Scaffold(
        topBar = {
            AppTopBar(
                unread = unreadAlerts,
                onAlerts = {
                    navController.navigate(ALERTS) { launchSingleTop = true }
                },
                onBack = if (current == ALERTS) ({ navController.popBackStack() }) else null
            )
        },
        bottomBar = {
            NavigationBar(containerColor = JournalPalette.Blush.soft) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab,
                        onClick = {
                            navController.navigate(tab) {
                                popUpTo("Home")
                                launchSingleTop = true
                            }
                        },
                        icon = {},
                        label = { Text(tab) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = JournalPalette.Ink,
                            unselectedTextColor = JournalPalette.InkSoft,
                            indicatorColor = JournalPalette.Rose.mid
                        )
                    )
                }
            }
        }
    ) { padding ->
        NavHost(navController, startDestination = "Home", modifier = Modifier.padding(padding)) {
            tabs.forEach { tab ->
                composable(tab) {
                    when (tab) {
                        "Profile" -> ProfileScreen(onSignOut = onSignOut)
                        "Home" -> DashboardScreen(
                            onOpenProgram = {
                                navController.navigate("Program") {
                                    popUpTo("Home")
                                    launchSingleTop = true
                                }
                            }
                        )
                        "Program" -> ProgramScreen()
                        "Connect" -> QRScreen()
                        else -> Placeholder(tab)
                    }
                }
            }
            composable(ALERTS) { AlertsScreen(alertsVm) }
        }
    }
}

/** Slim themed top bar: brand on the left, alerts bell on the right (back arrow on the Alerts screen). */
@Composable
private fun AppTopBar(unread: Int, onAlerts: () -> Unit, onBack: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(JournalPalette.Plum.light)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (onBack != null) {
            BarButton(Icons.Default.ArrowBack, "Back", onBack)
            Text("Alerts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = JournalPalette.Ink)
            Box(Modifier.size(48.dp)) // balances the back button so the title stays centered
        } else {
            Text(
                "Meeticulous ✧",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = JournalPalette.Ink,
                modifier = Modifier.padding(start = 8.dp)
            )
            Box {
                BarButton(
                    Icons.Default.Notifications,
                    if (unread > 0) "Open alerts, $unread unread" else "Open alerts",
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

@Composable
private fun BarButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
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
            Icon(icon, contentDescription = description, tint = JournalPalette.Ink, modifier = Modifier.size(20.dp))
        }
    }
}


@Composable
fun Placeholder(name: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(name)
    }
}

@Composable
fun MeeticulousRoot(vm: AuthViewModel = viewModel()) {
    val user by vm.user.collectAsState()
    if (user == null) {
        SignInScreen(vm)
    } else {
        MeeticulousApp(onSignOut = { vm.signOut() })
    }
}