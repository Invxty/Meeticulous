package com.example.meeticulous.ui.organizer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.VanillaCream
import com.example.meeticulous.viewmodel.SessionState

@Composable
fun OrganizerDashboardScreen(onSignOut: () -> Unit) {
    val context = LocalContext.current

    Column(
        Modifier
            .fillMaxSize()
            .background(JournalPalette.Cream)
            .systemBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Organizer dashboard",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = JournalPalette.Title
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Coming soon: create events, manage the program, and send announcements.",
            color = JournalPalette.InkSoft,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))

        // Opens the attendee tabs without signing out.
        Button(
            onClick = { SessionState.switchOrganizerMode(context, false) },
            colors = ButtonDefaults.buttonColors(
                containerColor = JournalPalette.Title,
                contentColor = VanillaCream
            ),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Switch to attendee view", fontWeight = FontWeight.Bold) }

        TextButton(onClick = onSignOut) {
            Text("Sign out", color = JournalPalette.Title, fontWeight = FontWeight.Bold)
        }
    }
}