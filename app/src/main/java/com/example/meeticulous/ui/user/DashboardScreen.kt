package com.example.meeticulous.ui.user

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.JournalTone
import com.example.meeticulous.viewmodel.HomeViewModel
import com.example.meeticulous.viewmodel.ProgramViewModel
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = JournalPalette.Ink
private val InkSoft = JournalPalette.InkSoft
private val Cream = JournalPalette.Cream
private val Rose = JournalPalette.Rose
private val Blush = JournalPalette.Blush
private val Mauve = JournalPalette.Mauve
private val Plum = JournalPalette.Plum

@Composable
fun DashboardScreen(
    onOpenProgram: () -> Unit,
    vm: ProgramViewModel = viewModel(),
    homeVm: HomeViewModel = viewModel()
) {
    val event by homeVm.event.collectAsState()
    val announcements by homeVm.announcements.collectAsState()
    val raw by vm.activities.collectAsState()
    val error by vm.error.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val selectedIds by vm.selectedIds.collectAsState()

    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }

    val activities = remember(raw) { raw.map { (id, a) -> toUiActivity(id, a) } }
    val selected = remember(activities, selectedIds) { activities.filter { it.id in selectedIds } }
    val clashes = remember(selected) { computeConflicts(selected).values.sumOf { it.size } / 2 }

    val ongoing = remember(activities, now) {
        activities.filter { it.statusAt(now) == ProgramStatus.ONGOING }
    }
    // Every session that starts at the next upcoming start time (parallel sessions included).
    val upNext = remember(activities, now) {
        val upcoming = activities.filter { it.statusAt(now) == ProgramStatus.UPCOMING && it.startMillis != null }
        val first = upcoming.minOfOrNull { it.startMillis ?: Long.MAX_VALUE }
        upcoming.filter { it.startMillis == first }
    }
    val mySoon = remember(selected, now) {
        selected
            .filter { it.statusAt(now) != ProgramStatus.COMPLETED && it.startMillis != null }
            .sortedBy { it.startMillis }
            .take(2)
    }

    val firstName = remember {
        FirebaseAuth.getInstance().currentUser?.displayName
            ?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotEmpty() }
    }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()) }
    val eventDateFormat = remember { SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()) }
    val postedFormat = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Plum.light, Blush.light, Rose.soft)))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(
                    if (firstName != null) "Hi, $firstName ✧" else "Hi there ✧",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink
                )
                Text(dateFormat.format(Date(now)), style = MaterialTheme.typography.bodyMedium, color = InkSoft)
            }

            // ── Event ────────────────────────────────────────────────────
            DashFolder(label = "Event ✦", tone = Blush) {
                val e = event
                if (e == null) {
                    Text("Event details are not available yet.", style = MaterialTheme.typography.bodyMedium, color = Ink)
                } else {
                    Text(
                        e.name.ifBlank { "Untitled event" },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Ink
                    )
                    e.date?.toDate()?.let { InfoRow(Icons.Default.DateRange, eventDateFormat.format(it)) }
                    if (e.venue.isNotBlank()) InfoRow(Icons.Default.LocationOn, e.venue)
                    if (e.description.isNotBlank()) {
                        Text(
                            e.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Ink,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // ── Happening now / Up next ──────────────────────────────────
            val nowLabel = if (ongoing.isNotEmpty()) "Happening now" else "Up next"
            DashFolder(label = nowLabel, tone = if (ongoing.isNotEmpty()) Mauve else Plum) {
                when {
                    isLoading -> PulseBlock()
                    activities.isEmpty() && error != null ->
                        Text(error ?: "The schedule could not be loaded.", style = MaterialTheme.typography.bodyMedium, color = Ink)
                    activities.isEmpty() ->
                        Text("No activities have been published yet.", style = MaterialTheme.typography.bodyMedium, color = Ink)
                    ongoing.isEmpty() && upNext.isEmpty() ->
                        Text("All activities have finished. Thanks for joining!", style = MaterialTheme.typography.bodyMedium, color = Ink)
                    else -> {
                        val shown = if (ongoing.isNotEmpty()) ongoing else upNext
                        shown.take(4).forEach { MiniActivityRow(it, timeFormat) }
                        if (shown.size > 4) {
                            Text("+ ${shown.size - 4} more at the same time", style = MaterialTheme.typography.labelMedium, color = InkSoft)
                        }
                        if (shown.size > 1) {
                            Text(
                                "${shown.size} sessions are running in parallel. Pick the one you want to attend.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft
                            )
                        }
                    }
                }
                if (activities.isNotEmpty()) JournalButton("See full program", onOpenProgram)
            }

            // ── My Program ───────────────────────────────────────────────
            DashFolder(label = "My Program ♡", tone = Rose) {
                if (selected.isEmpty()) {
                    Text(
                        "You haven’t added anything yet. Browse the Full Program and tap + on the activities you want to attend.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink
                    )
                    JournalButton("Browse Full Program", onOpenProgram)
                } else {
                    Text(
                        if (selected.size == 1) "1 activity saved" else "${selected.size} activities saved",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Ink
                    )
                    if (mySoon.isEmpty()) {
                        Text("All your saved activities have finished.", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                    } else {
                        Text("Next in your program", style = MaterialTheme.typography.labelLarge, color = InkSoft)
                        mySoon.forEach { MiniActivityRow(it, timeFormat) }
                    }
                    if (clashes > 0) {
                        val shape = RoundedCornerShape(14.dp)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(Blush.soft)
                                .border(1.5.dp, JournalPalette.Accent, shape)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = JournalPalette.Accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (clashes == 1) "1 schedule clash. Open the program to review it."
                                else "$clashes schedule clashes. Open the program to review them.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Ink
                            )
                        }
                    }
                    JournalButton("Open Program", onOpenProgram)
                }
            }

            // ── Announcements ────────────────────────────────────────────
            DashFolder(label = "Announcements", tone = Plum) {
                if (announcements.isEmpty()) {
                    Text("No announcements yet.", style = MaterialTheme.typography.bodyMedium, color = Ink)
                } else {
                    announcements.forEach { a ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.7f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (a.title.isNotBlank()) {
                                Text(a.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Ink)
                            }
                            Text(a.message, style = MaterialTheme.typography.bodyMedium, color = Ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            a.timestamp?.toDate()?.let {
                                Text(postedFormat.format(it), style = MaterialTheme.typography.labelSmall, color = InkSoft)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Folder-shaped card: a label tab on top, a pastel page below with a square top-left corner. */
@Composable
private fun DashFolder(
    label: String,
    tone: JournalTone,
    content: @Composable ColumnScope.() -> Unit
) {
    val bodyShape = RoundedCornerShape(topStart = 0.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = Ink,
            modifier = Modifier
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(Brush.verticalGradient(listOf(tone.mid, tone.soft)))
                .padding(horizontal = 18.dp, vertical = 8.dp)
        )
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(6.dp, bodyShape, ambientColor = Rose.deep.copy(alpha = 0.25f), spotColor = Rose.deep.copy(alpha = 0.25f))
                .clip(bodyShape)
                .background(Brush.verticalGradient(listOf(tone.soft, Cream)))
                .border(1.dp, tone.deep.copy(alpha = 0.55f), bodyShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun MiniActivityRow(activity: UiActivity, timeFormat: SimpleDateFormat) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            activity.startMillis?.let { timeFormat.format(Date(it)) } ?: "TBA",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = Ink,
            modifier = Modifier
                .width(78.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.7f))
                .padding(vertical = 8.dp, horizontal = 6.dp),
            maxLines = 1
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                activity.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = InkSoft, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(activity.venue, style = MaterialTheme.typography.bodySmall, color = InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun InfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = InkSoft, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Ink)
    }
}

@Composable
private fun JournalButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = Rose.mid, contentColor = Ink),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, Rose.deep)
    ) { Text(label, fontWeight = FontWeight.Bold) }
}

@Composable
private fun PulseBlock() {
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulseAlpha"
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .alpha(pulse)
            .clip(RoundedCornerShape(16.dp))
            .background(Plum.soft)
    )
}