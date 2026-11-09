package com.example.meeticulous.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.viewmodel.AuthViewModel

private val tabs = listOf("Home", "Program", "Alerts", "QR", "Profile")

@Composable
fun MeeticulousApp(onSignOut: () -> Unit) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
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
                        label = { Text(tab) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(navController, startDestination = "Home", modifier = Modifier.padding(padding)) {
            tabs.forEach { tab ->
                composable(tab) {
                    when (tab) {
                        "Profile" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Button(onClick = onSignOut) { Text("Sign out") }
                        }
                        "Program" -> ProgramScreen()
                        else -> Placeholder(tab)
                    }
                }
            }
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


