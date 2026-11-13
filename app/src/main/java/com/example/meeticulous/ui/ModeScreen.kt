package com.example.meeticulous.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.data.EventInfo
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.viewmodel.EventCodeViewModel
import com.example.meeticulous.viewmodel.JoinViewModel
import com.example.meeticulous.viewmodel.JoinedEvent
import com.example.meeticulous.viewmodel.DebugSeeder
import java.text.SimpleDateFormat
import java.util.Locale

// These screens live inside MeeticulousApp's Scaffold (top bar + bottom tabs), so they no longer
// add their own status-bar padding or Back buttons; the top bar's back arrow handles that.

/**
 * Opened from the events button in the top bar. Join with a code, switch between every event
 * you have joined, or go to the organizer tools.
 */
@Composable
fun EventsScreen(
    joined: List<JoinedEvent>,
    currentEventId: String?,
    onOpenEvent: (String) -> Unit,
    onShowAll: () -> Unit,
    onJoined: () -> Unit,
    onCreate: () -> Unit,
    onManage: () -> Unit,
    vm: JoinViewModel = viewModel()
) {
    var code by remember { mutableStateOf("") }
    val loading by vm.loading.collectAsState()
    val error by vm.error.collectAsState()
    val format = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    LazyColumn(
        Modifier.fillMaxSize().background(JournalPalette.Plum.light),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            var seedMsg by remember { mutableStateOf("") }
            OutlinedButton(onClick = { DebugSeeder.seed { seedMsg = it } }) { Text("DEV: create mock events") }
            if (seedMsg.isNotEmpty()) Text(seedMsg, color = JournalPalette.InkSoft)
        }
        // ── Join with a code ───────────────────────────────────────────
        item {
            Column {
                Text(
                    "Join an event",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = JournalPalette.Ink
                )
                Spacer(Modifier.height(4.dp))
                Text("Enter the code your organizer gave you.", color = JournalPalette.InkSoft)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(6)
                        vm.clearError()
                    },
                    label = { Text("Event code") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        vm.join(code) { id ->
                            code = ""
                            onJoined()
                        }
                    },
                    enabled = !loading && code.length == 6,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text("Join event")
                }
            }
        }

        // ── Every event the user has joined ────────────────────────────
        item {
            Text(
                "Your events",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = JournalPalette.Ink
            )

            if (joined.isEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text("You haven't joined any events yet.", color = JournalPalette.InkSoft)
            }
        }
        if (joined.isNotEmpty()) {
            item {
                ActionCard(
                    "All events",
                    if (currentEventId == null) "Showing all your events right now."
                    else "Show every event you joined together.",
                    onShowAll
                )
            }
        }

        items(joined, key = { it.eventId }) { e ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onOpenEvent(e.eventId) },
                colors = CardDefaults.cardColors(containerColor = JournalPalette.Blush.soft)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(e.name, style = MaterialTheme.typography.titleMedium, color = JournalPalette.Ink)
                    e.dateMillis?.let { Text(format.format(it), color = JournalPalette.InkSoft) }
                    if (e.venue.isNotBlank()) Text(e.venue, color = JournalPalette.InkSoft)
                    if (e.eventId == currentEventId) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Currently open",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = JournalPalette.Ink
                        )
                    }
                }
            }
        }

        // ── Organizer tools ────────────────────────────────────────────
        item {
            Text(
                "Organizer",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = JournalPalette.Ink
            )
        }
        item { ActionCard("Create an event", "Set up a new event and publish its program.", onCreate) }
        item { ActionCard("Manage my events", "Edit activities and send announcements for events you created.", onManage) }
    }
}

@Composable
private fun ActionCard(title: String, description: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = JournalPalette.Blush.soft)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = JournalPalette.Ink)
            Spacer(Modifier.height(4.dp))
            Text(description, color = JournalPalette.InkSoft)
        }
    }
}

/** Events the user owns (Manage). */
@Composable
fun EventPickerScreen(
    events: List<EventInfo>,
    emptyText: String,
    onSelect: (String) -> Unit
) {
    val format = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    Box(Modifier.fillMaxSize().background(JournalPalette.Plum.light)) {
        if (events.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(emptyText, color = JournalPalette.InkSoft)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(events, key = { it.id }) { e ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(e.id) },
                        colors = CardDefaults.cardColors(containerColor = JournalPalette.Blush.soft)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(e.name, style = MaterialTheme.typography.titleMedium, color = JournalPalette.Ink)
                            e.date?.toDate()?.let { Text(format.format(it), color = JournalPalette.InkSoft) }
                            if (e.venue.isNotBlank()) Text(e.venue, color = JournalPalette.InkSoft)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaceholderScreen(text: String) {
    Box(
        Modifier.fillMaxSize().background(JournalPalette.Plum.light).padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = JournalPalette.Ink)
    }
}

@Composable
fun EventCodeCard(vm: EventCodeViewModel = viewModel()) {
    val code by vm.code.collectAsState()
    val busy by vm.busy.collectAsState()
    val error by vm.error.collectAsState()
    val clipboard = LocalClipboardManager.current
    val current = code

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = JournalPalette.Blush.soft)
    ) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Event code", style = MaterialTheme.typography.titleMedium, color = JournalPalette.Ink)
            Spacer(Modifier.height(8.dp))
            Text(
                current ?: "No code yet",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (current != null) 6.sp else 0.sp,
                color = JournalPalette.Ink
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Attendees enter this code to see the program and alerts. " +
                        "Regenerating stops the old code from working for new attendees; " +
                        "people who already joined keep access.",
                style = MaterialTheme.typography.bodySmall,
                color = JournalPalette.InkSoft
            )
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.generate() }, enabled = !busy) {
                    Text(if (current == null) "Generate code" else "Regenerate")
                }
                if (current != null) {
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(current)) }) {
                        Text("Copy")
                    }
                }
            }
        }
    }
}

@Composable
fun OrganizerHomeScreen() {
    Column(
        Modifier.fillMaxSize().background(JournalPalette.Plum.light).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        EventCodeCard()
        Text("Activity and announcement tools go here.", color = JournalPalette.InkSoft)
    }
}