package com.example.meeticulous.ui.user

import android.content.ClipData
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.data.EventInfo
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.organizer.ManageEventContent
import com.example.meeticulous.ui.theme.VanillaCream
import com.example.meeticulous.viewmodel.AdminCodeViewModel
import com.example.meeticulous.viewmodel.EventCodeViewModel
import com.example.meeticulous.viewmodel.JoinViewModel
import com.example.meeticulous.viewmodel.JoinedEvent
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.launch

private val Ink = JournalPalette.Ink
private val InkSoft = JournalPalette.InkSoft
private val Title = JournalPalette.Title        // Rosewood
private val Cream = JournalPalette.Cream        // screen background
private val CardFill = JournalPalette.Card      // vanilla
private val Selected = JournalPalette.Rose.fill // blush tint

// These screens live inside MeeticulousApp's Scaffold (top bar + bottom tabs), so they do not
// add their own status-bar padding or Back buttons; the top bar's back arrow handles that.

/**
 * Opened from the events button in the top bar. Join an event with its code.
 * The other parameters are kept so existing callers still compile; they are unused for now.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun EventsScreen(
    joined: List<JoinedEvent>,
    currentEventId: String?,
    onOpenEvent: (String) -> Unit,
    onShowAll: () -> Unit,
    onJoined: () -> Unit,
    vm: JoinViewModel = viewModel()
) {
    var code by remember { mutableStateOf("") }
    val loading by vm.loading.collectAsState()
    val error by vm.error.collectAsState()

    LazyColumn(
        Modifier.fillMaxSize().background(Cream),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        // ── Join with a code ───────────────────────────────────────────
        item {
            Column {
                SectionTitle()
                Spacer(Modifier.height(2.dp))
                Text("Enter the code your organizer gave you.", color = InkSoft)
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
                    colors = fieldColors(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = JournalPalette.Accent, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        vm.join(code) { _ ->
                            code = ""
                            onJoined()
                        }
                    },
                    enabled = !loading && code.length == 6,
                    colors = primaryButtonColors(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = VanillaCream)
                    else Text("Join event", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Events the organizer owns and events joined as a collaborator. */
@Composable
fun EventPickerScreen(
    events: List<EventInfo>,
    collaboratedEvents: List<EventInfo>,
    emptyText: String,
    onSelect: (String) -> Unit,
    onSelectCollaborated: (String) -> Unit,
    onLeaveCollaborated: (String, (String?) -> Unit) -> Unit
) {
    val format = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    var leaveTarget by remember { mutableStateOf<EventInfo?>(null) }
    var leaving by remember { mutableStateOf(false) }
    var leaveError by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize().background(Cream)) {
        if (events.isEmpty() && collaboratedEvents.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(emptyText, color = InkSoft, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "owned-heading") {
                    Text("Events you own", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Title)
                }
                if (events.isEmpty()) {
                    item(key = "owned-empty") { Text("You haven't created any events yet.", color = InkSoft) }
                } else {
                    items(events, key = { "owned-${it.id}" }) { event ->
                        SimpleCard(onClick = { onSelect(event.id) }) {
                            Text(event.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
                            event.date?.toDate()?.let { Text(format.format(it), color = InkSoft) }
                            if (event.venue.isNotBlank()) Text(event.venue, color = InkSoft)
                        }
                    }
                }

                item(key = "collaborated-heading") {
                    Text("Events you joined as a collaborator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Title)
                }
                if (collaboratedEvents.isEmpty()) {
                    item(key = "collaborated-empty") { Text("You haven't joined any events as a collaborator yet.", color = InkSoft) }
                } else {
                    items(collaboratedEvents, key = { "collaborated-${it.id}" }) { event ->
                        SimpleCard(onClick = null) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    Modifier.weight(1f).clickable { onSelectCollaborated(event.id) },
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(event.name.ifBlank { "Collaborator event" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
                                    event.date?.toDate()?.let { Text(format.format(it), color = InkSoft) }
                                    if (event.venue.isNotBlank()) Text(event.venue, color = InkSoft)
                                }
                                TextButton(onClick = { leaveTarget = event; leaveError = null }) {
                                    Text("Leave", color = JournalPalette.Accent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
        leaveTarget?.let { event ->
            AlertDialog(
                onDismissRequest = { if (!leaving) leaveTarget = null },
                containerColor = Cream,
                title = { Text("Leave this event?", color = Title, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("You'll lose organizer access to ${event.name.ifBlank { "this event" }}.")
                        leaveError?.let { Text(it, color = JournalPalette.Accent) }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !leaving,
                        onClick = {
                            leaving = true
                            onLeaveCollaborated(event.id) { error ->
                                leaving = false
                                if (error == null) leaveTarget = null else leaveError = error
                            }
                        }
                    ) { Text(if (leaving) "Leaving…" else "Leave event", color = JournalPalette.Accent) }
                },
                dismissButton = {
                    TextButton(enabled = !leaving, onClick = { leaveTarget = null }) {
                        Text("Cancel", color = InkSoft)
                    }
                }
            )
        }
    }
}

@Suppress("unused")
@Composable
fun PlaceholderScreen(text: String) {
    Box(
        Modifier.fillMaxSize().background(Cream).padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Ink, textAlign = TextAlign.Center)
    }
}

@Composable
fun EventCodeCard(vm: EventCodeViewModel = viewModel()) {
    val code by vm.code.collectAsState()
    val busy by vm.busy.collectAsState()
    val error by vm.error.collectAsState()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val current = code

    SimpleCard(onClick = null) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("User event code", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
            Text(
                current ?: "No code yet",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (current != null) 6.sp else 0.sp,
                color = Title
            )
            Text(
                "Attendees enter this code to see the program and alerts. " +
                        "Regenerating stops the old code from working for new attendees; " +
                        "people who already joined keep access.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft,
                textAlign = TextAlign.Center
            )
            error?.let {
                Text(it, color = JournalPalette.Accent, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.generate() }, enabled = !busy, colors = primaryButtonColors()) {
                    Text(if (current == null) "Generate code" else "Regenerate", fontWeight = FontWeight.Bold)
                }
                if (current != null) {
                    OutlinedButton(
                        onClick = { scope.launch { clipboard.setClipEntry(ClipData.newPlainText("Event code", current).toClipEntry()) } },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Title),
                        border = BorderStroke(1.dp, Title)
                    ) { Text("Copy", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

/** Admin event code: same layout and behaviour as [EventCodeCard], backed by [AdminCodeViewModel]. */
@Suppress("unused")
@Composable
fun AdminCodeCard(vm: AdminCodeViewModel = viewModel()) {
    val code by vm.code.collectAsState()
    val busy by vm.busy.collectAsState()
    val error by vm.error.collectAsState()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val current = code

    SimpleCard(onClick = null) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Admin event code", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
            Text(
                current ?: "No code yet",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (current != null) 6.sp else 0.sp,
                color = Title
            )
            Text(
                "For admin access and event management. Keep it private. " +
                        "Regenerating stops the old code from working.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft,
                textAlign = TextAlign.Center
            )
            error?.let {
                Text(it, color = JournalPalette.Accent, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.generate() }, enabled = !busy, colors = primaryButtonColors()) {
                    Text(if (current == null) "Generate code" else "Regenerate", fontWeight = FontWeight.Bold)
                }
                if (current != null) {
                    OutlinedButton(
                        onClick = { scope.launch { clipboard.setClipEntry(ClipData.newPlainText("Admin code", current).toClipEntry()) } },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Title),
                        border = BorderStroke(1.dp, Title)
                    ) { Text("Copy", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun OrganizerHomeScreen() {
    // User + admin event codes and the full program of the managed event, with add / edit / delete.
    ManageEventContent()
}

// ── Small shared pieces for this file ────────────────────────────────────────

@Composable
private fun SectionTitle() {
    Text(
        "Join an event",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.ExtraBold,
        color = Title
    )
}

/** Plain vanilla card with a thin border. The selected one is filled blush with a Rosewood border. */
@Composable
private fun SimpleCard(
    onClick: (() -> Unit)?,
    selected: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) Selected else CardFill)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Title else Title.copy(alpha = 0.25f),
                shape = shape
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content
    )
}

@Composable
private fun primaryButtonColors() = ButtonDefaults.buttonColors(
    containerColor = Title,
    contentColor = VanillaCream,
    disabledContainerColor = Title.copy(alpha = 0.35f),
    disabledContentColor = VanillaCream
)

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Ink,
    unfocusedTextColor = Ink,
    focusedContainerColor = CardFill,
    unfocusedContainerColor = CardFill,
    focusedBorderColor = Title,
    unfocusedBorderColor = Title.copy(alpha = 0.35f),
    focusedLabelColor = Title,
    unfocusedLabelColor = InkSoft,
    cursorColor = Title
)