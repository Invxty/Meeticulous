package com.example.meeticulous.ui.user

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.viewmodel.AlertItem
import com.example.meeticulous.viewmodel.AlertsViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AlertsScreen(vm: AlertsViewModel) {
    val alerts by vm.alerts.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val error by vm.error.collectAsState()
    val unread by vm.unreadCount.collectAsState()

    // Expanded alerts stay open until tapped again or the screen is closed (plain remember, not saveable).
    var expandedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmDelete by remember { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val postedFormat = remember { SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()) }

    // Drop selections of alerts that no longer exist (e.g. just deleted).
    LaunchedEffect(alerts) {
        val ids = alerts.map { it.announcement.id }.toSet()
        selectedIds = selectedIds.filter { it in ids }.toSet()
        expandedIds = expandedIds.filter { it in ids }.toSet()
        if (alerts.isEmpty()) selecting = false
    }

    val pageShape = RoundedCornerShape(24.dp)

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    // Original colors, but the top fades in from the header's Cream so there's no seam.
                    0f to JournalPalette.Cream,
                    0.12f to JournalPalette.Plum.light,
                    0.5f to JournalPalette.Blush.light,
                    1f to JournalPalette.Rose.soft
                )
            )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(16.dp)
                .shadow(6.dp, pageShape, ambientColor = JournalPalette.Rose.deep.copy(alpha = 0.25f), spotColor = JournalPalette.Rose.deep.copy(alpha = 0.25f))
                .clip(pageShape)
                .background(Brush.verticalGradient(listOf(JournalPalette.Rose.soft, JournalPalette.Cream, JournalPalette.Cream)))
                .border(1.dp, JournalPalette.Rose.deep.copy(alpha = 0.55f), pageShape)
                .binderHoles()
        ) {
            if (alerts.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 28.dp, end = 14.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selecting) {
                        val allSelected = selectedIds.size == alerts.size
                        Text(
                            if (selectedIds.isEmpty()) "Select alerts" else "${selectedIds.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = JournalPalette.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        HeaderPill(if (allSelected) "Clear" else "Select all") {
                            selectedIds = if (allSelected) emptySet() else alerts.map { it.announcement.id }.toSet()
                        }
                        HeaderPill("Done") { selecting = false; selectedIds = emptySet() }
                    } else {
                        Text(
                            if (unread == 0) "All caught up" else if (unread == 1) "1 unread" else "$unread unread",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = JournalPalette.Ink,
                            modifier = Modifier.weight(1f)
                        )
                        HeaderPill("Select") { selecting = true }
                    }
                }
                if (error != null) {
                    Text(
                        error ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = JournalPalette.Accent,
                        modifier = Modifier.padding(start = 28.dp, end = 14.dp, top = 6.dp)
                    )
                }
            }

            when {
                isLoading -> ProgramSkeleton()

                alerts.isEmpty() && error != null ->
                    JournalMessage(
                        mark = "☁",
                        title = "Alerts not available",
                        body = error ?: "Alerts could not be loaded."
                    )

                alerts.isEmpty() ->
                    JournalMessage(
                        mark = "♡",
                        title = "You’re all caught up",
                        body = "New announcements from the organizers will show up here."
                    )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 28.dp, end = 14.dp, top = 10.dp, bottom = if (selecting) 88.dp else 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(alerts, key = { it.announcement.id }) { item ->
                        val id = item.announcement.id
                        AlertCard(
                            item = item,
                            expanded = id in expandedIds,
                            selecting = selecting,
                            selected = id in selectedIds,
                            postedFormat = postedFormat,
                            onToggle = {
                                if (selecting) {
                                    selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                                } else if (id in expandedIds) {
                                    expandedIds = expandedIds - id
                                } else {
                                    expandedIds = expandedIds + id
                                    if (!item.isRead) vm.markRead(id) // opening an alert marks it read
                                }
                            }
                        )
                    }
                }
            }
        }

        if (selecting && selectedIds.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = { confirmDelete = true },
                icon = { Icon(Icons.Default.Delete, contentDescription = null) },
                text = { Text("Delete (${selectedIds.size})", fontWeight = FontWeight.Bold) },
                shape = RoundedCornerShape(18.dp),
                containerColor = JournalPalette.Accent,
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            )
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
        )
    }

    if (confirmDelete) {
        val count = selectedIds.size
        val titles = alerts
            .filter { it.announcement.id in selectedIds }
            .map { announcementTitle(it.announcement.title.ifBlank { "Announcement" }).toString() }
        val shown = titles.take(5)
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = JournalPalette.Cream,
            title = {
                Text(
                    if (count == 1) "Remove 1 alert?" else "Remove $count alerts?",
                    color = JournalPalette.Title,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    shown.forEach {
                        Text(
                            "• $it",
                            color = JournalPalette.Ink,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (titles.size > shown.size) {
                        Text(
                            "+${titles.size - shown.size} more",
                            color = JournalPalette.InkSoft,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        "Removed from your list only. Organizers’ announcements aren’t affected.",
                        color = JournalPalette.InkSoft,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ids = selectedIds.toList()
                        confirmDelete = false
                        selecting = false
                        selectedIds = emptySet()
                        expandedIds = expandedIds - ids.toSet()
                        ids.forEach { vm.delete(it) }
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            val result = snackbar.showSnackbar(
                                if (ids.size == 1) "Alert deleted" else "${ids.size} alerts deleted",
                                "Undo"
                            )
                            if (result == SnackbarResult.ActionPerformed) ids.forEach { vm.restore(it) }
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JournalPalette.Accent,
                        contentColor = Color.White
                    )
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", color = JournalPalette.Ink)
                }
            }
        )
    }
}

/** Small rounded button in the header row (Select, Select all, Clear, Done). */
@Composable
private fun HeaderPill(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = JournalPalette.Ink,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.75f))
            .border(1.dp, JournalPalette.Title, CircleShape)
            .clickable(onClickLabel = text, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    )
}

@Composable
private fun AlertCard(
    item: AlertItem,
    expanded: Boolean,
    selecting: Boolean,
    selected: Boolean,
    postedFormat: SimpleDateFormat,
    onToggle: () -> Unit
) {
    val a = item.announcement
    val unread = !item.isRead
    val tone = if (unread) JournalPalette.Rose else JournalPalette.Blush
    val shape = RoundedCornerShape(22.dp)

    Row(
        Modifier
            .fillMaxWidth()
            .shadow(4.dp, shape, ambientColor = JournalPalette.Rose.deep.copy(alpha = 0.22f), spotColor = JournalPalette.Rose.deep.copy(alpha = 0.22f))
            .clip(shape)
            .background(tone.cardBrush)
            .border(
                width = if (unread || selected) 1.5.dp else 1.dp,
                color = when {
                    selected -> JournalPalette.Title
                    unread -> JournalPalette.Accent
                    else -> tone.deep.copy(alpha = 0.6f)
                },
                shape = shape
            )
            .stitched(tone.deep.copy(alpha = 0.7f))
            .clickable(
                onClickLabel = when {
                    selecting -> if (selected) "Deselect alert" else "Select alert"
                    expanded -> "Collapse alert"
                    else -> "Open alert"
                },
                onClick = onToggle
            )
            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (selecting) {
            // The whole card is the tap target, so the checkbox only shows the state.
            Box(Modifier.padding(top = 9.dp)) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(
                        checkedColor = JournalPalette.Title,
                        uncheckedColor = JournalPalette.Title.copy(alpha = 0.6f),
                        checkmarkColor = JournalPalette.Cream
                    )
                )
            }
        } else {
            Box(
                Modifier
                    .padding(top = 12.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (unread) JournalPalette.Accent else Color.Transparent)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                announcementTitle(a.title.ifBlank { "Announcement" }),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (unread) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = JournalPalette.Title,
                maxLines = if (expanded) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                formatAnnouncement(a.message),
                style = MaterialTheme.typography.bodyMedium,
                color = JournalPalette.Ink,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis
            )
            a.timestamp?.toDate()?.let {
                Text(postedFormat.format(it), style = MaterialTheme.typography.labelSmall, color = JournalPalette.InkSoft)
            }
        }
    }
}