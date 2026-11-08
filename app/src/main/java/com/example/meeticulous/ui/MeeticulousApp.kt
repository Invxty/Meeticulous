package com.example.meeticulous.ui   // change to your package name

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.*

private val tabs = listOf("Home", "Program", "Alerts", "QR", "Profile")

@Composable
fun MeeticulousApp() {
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
                composable(tab) { Placeholder(tab) }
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