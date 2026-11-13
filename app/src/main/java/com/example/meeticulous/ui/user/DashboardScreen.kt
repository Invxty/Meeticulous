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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.data.EventInfo
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.JournalTone
import com.example.meeticulous.viewmodel.JoinedEvent
import com.example.meeticulous.viewmodel.HomeViewModel
import com.example.meeticulous.viewmodel.ProfileViewModel
import com.example.meeticulous.viewmodel.ProgramViewModel
import com.example.meeticulous.viewmodel.SessionState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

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
    homeVm: HomeViewModel = viewModel(),
    profileVm: ProfileViewModel = viewModel()
) {
    val events by homeVm.events.collectAsState()
    val raw by vm.activities.collectAsState()
    val error by vm.error.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val selectedIds by vm.selectedIds.collectAsState()

    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000.milliseconds)
            value = System.currentTimeMillis()
        }
    }

    val activities = remember(raw) { raw.map { (id, a) -> toUiActivity(id, a) } }
    val joined by SessionState.joined.collectAsState()
    val shownEventIds by SessionState.selectedEventIds.collectAsState() // empty = all events
    val homeError by homeVm.error.collectAsState()
    val eventNames = remember(joined) { joined.associate { it.eventId to it.name } }
    val eventOf = remember(raw) { raw.associate { (id, a) -> id to a.eventId } }

    val labelFor: (UiActivity) -> String? = { a ->
        if (events.size > 1) eventNames[eventOf[a.id]] else null
    }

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

    val profile by profileVm.profile.collectAsState()
    val username = profile.username.trim().takeIf { it.isNotEmpty() }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()) }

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
                    if (username != null) "Hello $username ✧" else "Hello there ✧",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink
                )
                Text(dateFormat.format(Date(now)), style = MaterialTheme.typography.bodyMedium, color = InkSoft)
            }

            // ── Event Filter ───────────────────────────────────
            if (joined.size > 1) {
                EventFilterRow(
                    joined = joined,
                    shown = shownEventIds,
                    onAll = { SessionState.showAll() },
                    onToggle = { SessionState.toggleEvent(it) }
                )
            }

            // ── Event (bulletin board) ───────────────────────────────────
            when {
                events.isEmpty() -> {
                    EventBulletin(null)
                    if (joined.isNotEmpty() && homeError != null) {
                        Text("Could not load events: $homeError", style = MaterialTheme.typography.bodySmall, color = Ink)
                    }
                }
                events.size == 1 -> EventBulletin(events.first())
                else -> EventStrip(events)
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
                        val shown = ongoing.ifEmpty { upNext }
                        shown.take(4).forEach { MiniActivityRow(it, timeFormat, labelFor(it)) }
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
                        mySoon.forEach { MiniActivityRow(it, timeFormat, labelFor(it)) }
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

        }
    }
}

/**
 * Event details styled as a notice pinned to a bulletin board: a dotted board, a slightly tilted
 * paper with a pushpin, and a tear-off style date block.
 */
@Composable
private fun EventBulletin(event: EventInfo?) {
    val boardShape = RoundedCornerShape(24.dp)
    val paperShape = RoundedCornerShape(8.dp)
    val date = event?.date?.toDate()

    Box(
        Modifier
            .fillMaxWidth()
            .shadow(6.dp, boardShape, ambientColor = Rose.deep.copy(alpha = 0.25f), spotColor = Rose.deep.copy(alpha = 0.25f))
            .clip(boardShape)
            .background(Brush.verticalGradient(listOf(Plum.soft, Blush.soft)))
            .border(1.dp, Plum.deep.copy(alpha = 0.55f), boardShape)
            .drawBehind {
                // faint cork-like dots
                val step = 16.dp.toPx()
                var y = step / 2
                while (y < size.height) {
                    var x = step / 2
                    while (x < size.width) {
                        drawCircle(JournalPalette.Accent.copy(alpha = 0.18f), radius = 1.3.dp.toPx(), center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
            .padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 24.dp)
    ) {
        Box(Modifier.fillMaxWidth().rotate(-1.5f)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .shadow(4.dp, paperShape)
                    .clip(paperShape)
                    .background(Cream)
                    .stitched(Rose.deep.copy(alpha = 0.7f), corner = 8.dp, inset = 5.dp)
                    .padding(start = 16.dp, end = 16.dp, top = 26.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "✦ EVENT NOTICE ✦",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp,
                    color = InkSoft
                )
                if (event == null) {
                    Text("Event details are not available yet.", style = MaterialTheme.typography.bodyMedium, color = Ink)
                } else {
                    Row(verticalAlignment = Alignment.Top) {
                        if (date != null) {
                            DateBlock(date)
                            Spacer(Modifier.width(14.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                event.name.ifBlank { "Untitled event" },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Ink
                            )
                            if (event.venue.isNotBlank()) InfoRow(Icons.Default.LocationOn, event.venue)
                        }
                    }
                    if (event.description.isNotBlank()) {
                        Text(
                            event.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Ink,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // pushpin
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-12).dp)
                    .size(24.dp)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Rose.light, JournalPalette.Accent),
                            center = Offset(18f, 18f),
                            radius = 48f
                        )
                    )
            )
        }
    }
}


@Composable
private fun EventFilterRow(
    joined: List<JoinedEvent>,
    shown: Set<String>, // empty = all events
    onAll: () -> Unit,
    onToggle: (String) -> Unit
) {
    val colors = FilterChipDefaults.filterChipColors(
        containerColor = Blush.soft,
        labelColor = InkSoft,
        selectedContainerColor = Rose.mid,
        selectedLabelColor = Ink
    )
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(selected = shown.isEmpty(), onClick = onAll, label = { Text("All events") }, colors = colors)
        joined.forEach { e ->
            FilterChip(
                selected = e.eventId in shown,
                onClick = { onToggle(e.eventId) },
                label = { Text(e.name.ifBlank { "Event" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = colors
            )
        }
    }
}

/** compact list of every event being shown (used when more than one is on screen). */
@Composable
private fun EventStrip(events: List<EventInfo>) {
    val dateFormat = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    DashFolder(label = "Your events · ${events.size}", tone = Plum) {
        events.forEach { e ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.7f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    e.name.ifBlank { "Untitled event" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink
                )
                e.date?.toDate()?.let {
                    Text(dateFormat.format(it), style = MaterialTheme.typography.bodySmall, color = InkSoft)
                }
                if (e.venue.isNotBlank()) InfoRow(Icons.Default.LocationOn, e.venue)
            }
        }
    }
}

/** Tear-off calendar block: month and year on a band, big day number, weekday. */
@Composable
private fun DateBlock(date: Date) {
    val monthYear = remember(date) { SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(date).uppercase() }
    val day = remember(date) { SimpleDateFormat("d", Locale.getDefault()).format(date) }
    val weekday = remember(date) { SimpleDateFormat("EEE", Locale.getDefault()).format(date) }
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .width(78.dp)
            .clip(shape)
            .background(Color.White)
            .border(1.dp, Rose.deep, shape),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            monthYear,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().background(Rose.mid).padding(vertical = 4.dp)
        )
        Text(day, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = Ink)
        Text(
            weekday,
            style = MaterialTheme.typography.labelMedium,
            color = InkSoft,
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }
}

/** Folder-shaped card: a label tab on top, a pastel page below with a square top-left corner. */
@Composable
fun DashFolder(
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
private fun MiniActivityRow(activity: UiActivity, timeFormat: SimpleDateFormat, eventName: String? = null) {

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
            if (!eventName.isNullOrBlank()) {
                Text(
                    eventName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = InkSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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