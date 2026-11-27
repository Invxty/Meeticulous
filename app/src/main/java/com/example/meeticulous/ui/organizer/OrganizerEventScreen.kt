package com.example.meeticulous.ui.organizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.viewmodel.AdminJoinViewModel

private val InkSoft = JournalPalette.InkSoft
private val Title = JournalPalette.Title
private val Cream = JournalPalette.Cream
private val CardFill = JournalPalette.Card

/**
 * Organizer version of the events screen (the calendar button in the top bar).
 * Attendees see "Join an event" here; organizers see Create and Organize.
 */
@Composable
fun OrganizerEventsScreen(
    onCreate: () -> Unit,
    onManage: () -> Unit,
    onJoinedAsOrganizer: (String) -> Unit,
    vm: AdminJoinViewModel = viewModel(),
) {
    var code by remember { mutableStateOf("") }
    val loading by vm.loading.collectAsState()
    val error by vm.error.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .background(Cream)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Organizer",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = Title,
        )
        ActionCard("Create an event", "Set up a new event and build its program.", onCreate)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CardFill)
                .border(1.dp, Title.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Join as an organizer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JournalPalette.Ink)
            Text("Enter the admin code shared by the event creator.", color = InkSoft)
            OutlinedTextField(
                value = code,
                onValueChange = {
                    code = it.uppercase().filter(Char::isLetterOrDigit).take(6)
                    vm.clearError()
                },
                label = { Text("Admin code") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = JournalPalette.Ink,
                    unfocusedTextColor = JournalPalette.Ink,
                    focusedContainerColor = CardFill,
                    unfocusedContainerColor = CardFill,
                    focusedBorderColor = Title,
                    unfocusedBorderColor = Title.copy(alpha = 0.45f),
                    focusedLabelColor = Title,
                    unfocusedLabelColor = InkSoft,
                    cursorColor = Title,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let { Text(it, color = JournalPalette.Accent, fontWeight = FontWeight.Bold) }
            Button(
                onClick = {
                    vm.join(code) { eventId ->
                        code = ""
                        onJoinedAsOrganizer(eventId)
                    }
                },
                enabled = !loading && (code.length == 6),
                colors = ButtonDefaults.buttonColors(containerColor = Title, contentColor = JournalPalette.Cream),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (loading) CircularProgressIndicator(Modifier.padding(2.dp), strokeWidth = 2.dp)
                else Text("Join event", fontWeight = FontWeight.Bold)
            }
        }

        ActionCard(
            "Organize my events",
            "Manage events you own and events where you're a collaborator.",
            onManage
        )
    }
}

@Composable
private fun ActionCard(title: String, description: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardFill)
            .border(1.dp, Title.copy(alpha = 0.25f), shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JournalPalette.Ink)
        Text(description, color = InkSoft)
    }
}