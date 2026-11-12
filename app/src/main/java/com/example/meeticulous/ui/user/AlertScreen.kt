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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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

    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDeleteAll by rememberSaveable { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val postedFormat = remember { SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()) }

    val pageShape = RoundedCornerShape(24.dp)

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(JournalPalette.Plum.light, JournalPalette.Blush.light, JournalPalette.Rose.soft)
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
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (unread == 0) "All caught up" else if (unread == 1) "1 unread" else "$unread unread",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = JournalPalette.Ink,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "Delete all",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = JournalPalette.Ink,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.75f))
                            .border(1.dp, JournalPalette.Accent, CircleShape)
                            .clickable(onClickLabel = "Delete all alerts", role = Role.Button) { confirmDeleteAll = true }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    )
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
                    contentPadding = PaddingValues(start = 28.dp, end = 14.dp, top = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(alerts, key = { it.announcement.id }) { item ->
                        val id = item.announcement.id
                        AlertCard(
                            item = item,
                            expanded = expandedId == id,
                            postedFormat = postedFormat,
                            onToggle = {
                                if (expandedId == id) {
                                    expandedId = null
                                } else {
                                    expandedId = id
                                    if (!item.isRead) vm.markRead(id) // opening an alert marks it read
                                }
                            },
                            onDelete = {
                                if (expandedId == id) expandedId = null
                                vm.delete(id)
                                scope.launch {
                                    snackbar.currentSnackbarData?.dismiss()
                                    val result = snackbar.showSnackbar("Alert deleted", "Undo")
                                    if (result == SnackbarResult.ActionPerformed) vm.restore(id)
                                }
                            }
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
        )
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            containerColor = JournalPalette.Cream,
            title = { Text("Delete all alerts?", color = JournalPalette.Ink, fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    "This clears your alerts list. The organizers’ announcements are not affected.",
                    color = JournalPalette.Ink
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAll = false
                    expandedId = null
                    vm.deleteAll()
                    scope.launch {
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar("All alerts deleted")
                    }
                }) { Text("Delete all", color = JournalPalette.Ink, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) {
                    Text("Cancel", color = JournalPalette.InkSoft)
                }
            }
        )
    }
}

@Composable
private fun AlertCard(
    item: AlertItem,
    expanded: Boolean,
    postedFormat: SimpleDateFormat,
    onToggle: () -> Unit,
    onDelete: () -> Unit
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
                width = if (unread) 1.5.dp else 1.dp,
                color = if (unread) JournalPalette.Accent else tone.deep.copy(alpha = 0.6f),
                shape = shape
            )
            .stitched(tone.deep.copy(alpha = 0.7f))
            .clickable(onClickLabel = if (expanded) "Collapse alert" else "Open alert", onClick = onToggle)
            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .padding(top = 12.dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(if (unread) JournalPalette.Accent else Color.Transparent)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                a.title.ifBlank { "Announcement" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (unread) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = JournalPalette.Ink,
                maxLines = if (expanded) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                a.message,
                style = MaterialTheme.typography.bodyMedium,
                color = JournalPalette.Ink,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis
            )
            a.timestamp?.toDate()?.let {
                Text(postedFormat.format(it), style = MaterialTheme.typography.labelSmall, color = JournalPalette.InkSoft)
            }
        }
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClickLabel = "Delete alert", role = Role.Button, onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Delete,
                contentDescription = "Delete alert",
                tint = JournalPalette.Accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}