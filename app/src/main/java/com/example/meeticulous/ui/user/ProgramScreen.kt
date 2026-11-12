package com.example.meeticulous.ui.user

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.data.EventActivity
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.JournalTone
import com.example.meeticulous.viewmodel.ProgramViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ───────────────────────── Models & schedule logic ─────────────────────────

enum class ProgramStatus(val label: String) {
    UPCOMING("Upcoming"),
    ONGOING("Ongoing"),
    COMPLETED("Completed")
}

enum class StatusFilter(val label: String) {
    ALL("All"),
    UPCOMING("Upcoming"),
    ONGOING("Ongoing"),
    COMPLETED("Done");

    fun matches(status: ProgramStatus): Boolean = when (this) {
        ALL -> true
        UPCOMING -> status == ProgramStatus.UPCOMING
        ONGOING -> status == ProgramStatus.ONGOING
        COMPLETED -> status == ProgramStatus.COMPLETED
    }
}

/**
 * Screen-level model. ProgramScreen maps the Firestore activity onto this once,
 * so none of the UI, filtering or conflict code depends on the backend model.
 */
data class UiActivity(
    val id: String,
    val title: String,
    val description: String?,
    val startMillis: Long?,
    val endMillis: Long?,
    val venue: String,
    val speaker: String?,
    val eventName: String?
) {
    /** End time, with a 1-minute floor so zero-length or missing end times still compare sensibly. */
    val effectiveEnd: Long?
        get() = startMillis?.let { s -> maxOf(endMillis ?: s, s + 60_000L) }

    fun statusAt(now: Long): ProgramStatus {
        val start = startMillis ?: return ProgramStatus.UPCOMING
        val end = effectiveEnd ?: return ProgramStatus.UPCOMING
        return when {
            now < start -> ProgramStatus.UPCOMING
            now >= end -> ProgramStatus.COMPLETED
            else -> ProgramStatus.ONGOING
        }
    }

    /** True when the two time ranges share any time. Back-to-back activities do not overlap. */
    fun overlaps(other: UiActivity): Boolean {
        if (other.id == id) return false
        val s1 = startMillis ?: return false
        val e1 = effectiveEnd ?: return false
        val s2 = other.startMillis ?: return false
        val e2 = other.effectiveEnd ?: return false
        return s1 < e2 && s2 < e1
    }

    fun timeRange(fmt: SimpleDateFormat): String {
        val s = startMillis ?: return "Time to be announced"
        val e = endMillis ?: return fmt.format(Date(s))
        return "${fmt.format(Date(s))} – ${fmt.format(Date(e))}"
    }
}

/** Activity id -> the other selected activities it overlaps with. Only clashing ids are present. */
fun computeConflicts(selected: List<UiActivity>): Map<String, List<UiActivity>> =
    selected
        .associate { a -> a.id to selected.filter { a.overlaps(it) } }
        .filterValues { it.isNotEmpty() }

/**
 * Maps the Firestore activity to the UI model (shared by the Dashboard and Program screens).
 * EventActivity has no event reference (the app loads a single event), so eventName stays null.
 */
fun toUiActivity(docId: String, a: EventActivity): UiActivity = UiActivity(
    id = docId,
    title = a.title,
    description = a.description.takeIf { it.isNotBlank() },
    startMillis = a.startTime?.toDate()?.time,
    endMillis = a.endTime?.toDate()?.time,
    venue = a.venue,
    speaker = a.speaker.takeIf { it.isNotBlank() },
    eventName = null
)

const val NO_DATE = Long.MAX_VALUE
const val ALL_DATES = -1L

data class SlotGroup(val startMillis: Long?, val items: List<UiActivity>)

data class DayGroup(val dayKey: Long, val label: String, val slots: List<SlotGroup>) {
    val count: Int get() = slots.sumOf { it.items.size }
}

fun dayStartOf(millis: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

/**
 * Date -> start-time slot -> activities.
 * Several activities can share a slot (parallel sessions); every one of them is kept.
 */
fun buildDayGroups(activities: List<UiActivity>): List<DayGroup> {
    val labelFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
    val sorted = activities.sortedWith(
        compareBy<UiActivity>(
            { it.startMillis ?: Long.MAX_VALUE },
            { it.effectiveEnd ?: Long.MAX_VALUE },
            { it.title.lowercase() }
        )
    )
    return sorted
        .groupBy { it.startMillis?.let(::dayStartOf) ?: NO_DATE }
        .map { (day, items) ->
            DayGroup(
                dayKey = day,
                label = if (day == NO_DATE) "Date to be announced" else labelFmt.format(Date(day)),
                slots = items.groupBy { it.startMillis }.map { (start, group) -> SlotGroup(start, group) }
            )
        }
}

// ───────────────────────── Journal UI components ─────────────────────────

private val Ink = JournalPalette.Ink
private val InkSoft = JournalPalette.InkSoft
private val Cream = JournalPalette.Cream
private val Rose = JournalPalette.Rose
private val Blush = JournalPalette.Blush
private val Mauve = JournalPalette.Mauve
private val Plum = JournalPalette.Plum

enum class CardMode { FULL, MINE }

// ───────────────────────── Paper details ─────────────────────────

/** Dashed "stitching" just inside a rounded shape. Place after .background() so it draws on top. */
fun Modifier.stitched(color: Color, corner: Dp = 22.dp, inset: Dp = 5.dp): Modifier = drawBehind {
    val i = inset.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(i, i),
        size = Size(size.width - 2 * i, size.height - 2 * i),
        cornerRadius = CornerRadius((corner - inset).toPx()),
        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
    )
}

/** Binder punch-holes down the left edge of the folder page. */
fun Modifier.binderHoles(): Modifier = drawBehind {
    val r = 5.dp.toPx()
    val x = 12.dp.toPx()
    var y = 34.dp.toPx()
    while (y < size.height - 16.dp.toPx()) {
        drawCircle(color = Cream, radius = r, center = Offset(x, y))
        drawCircle(
            color = Rose.deep.copy(alpha = 0.35f),
            radius = r,
            center = Offset(x, y),
            style = Stroke(width = 1.dp.toPx())
        )
        y += 64.dp.toPx()
    }
}

// ───────────────────────── Connectivity ─────────────────────────

private fun ConnectivityManager.isOnlineNow(): Boolean =
    getNetworkCapabilities(activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

/** Needs android.permission.ACCESS_NETWORK_STATE. Falls back to "online" if it is missing. */
@Composable
fun rememberIsOnline(): Boolean {
    val context = LocalContext.current
    val cm = remember { context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
    var online by remember { mutableStateOf(runCatching { cm?.isOnlineNow() ?: true }.getOrDefault(true)) }
    DisposableEffect(cm) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { online = true }
            override fun onLost(network: Network) { online = runCatching { cm?.isOnlineNow() ?: true }.getOrDefault(true) }
        }
        val registered = runCatching { cm?.registerDefaultNetworkCallback(callback) }.isSuccess
        onDispose { if (registered) runCatching { cm?.unregisterNetworkCallback(callback) } }
    }
    return online
}

// ───────────────────────── Header + folder tabs ─────────────────────────

@Composable
fun ProgramHeader(savedCount: Int) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Program Flow ✧",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Ink
            )
            Text(
                "Browse the schedule, keep what you love",
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft
            )
        }
        Text(
            "♡ $savedCount saved",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Ink,
            modifier = Modifier
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Blush.light, Blush.mid)))
                .border(1.dp, Blush.deep, CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

/** Tab 0 = Full Program (plum folder), tab 1 = My Program (rose folder). */
@Composable
fun FolderTabs(selectedTab: Int, savedCount: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        FolderTab("Full Program", Plum, selectedTab == 0, Modifier.weight(1f)) { onSelect(0) }
        FolderTab("My Program · $savedCount", Rose, selectedTab == 1, Modifier.weight(1f)) { onSelect(1) }
    }
}

@Composable
private fun FolderTab(label: String, tone: JournalTone, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val height by animateDpAsState(if (selected) 48.dp else 38.dp, label = "tabHeight")
    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    Box(
        modifier
            .height(height)
            .clip(shape)
            .background(
                if (selected) Brush.verticalGradient(listOf(tone.mid, tone.soft))
                else Brush.verticalGradient(listOf(tone.soft.copy(alpha = 0.55f), tone.soft.copy(alpha = 0.55f)))
            )
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            color = Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The folder page. Its top corner next to the selected tab is square so tab and page read as one piece. */
@Composable
fun FolderBody(
    selectedTab: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val tone = if (selectedTab == 0) Plum else Rose
    val shape = RoundedCornerShape(
        topStart = if (selectedTab == 0) 0.dp else 24.dp,
        topEnd = if (selectedTab == 1) 0.dp else 24.dp,
        bottomStart = 24.dp,
        bottomEnd = 24.dp
    )
    Column(
        modifier
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .shadow(6.dp, shape, ambientColor = Rose.deep.copy(alpha = 0.25f), spotColor = Rose.deep.copy(alpha = 0.25f))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tone.soft, Cream, Cream)))
            .border(1.dp, tone.deep.copy(alpha = 0.55f), shape)
            .binderHoles()
    ) { content() }
}

// ───────────────────────── Filters ─────────────────────────

@Composable
fun FilterStrip(
    days: List<Long>,
    selectedDay: Long,
    onDay: (Long) -> Unit,
    status: StatusFilter,
    onStatus: (StatusFilter) -> Unit,
    events: List<String>,
    selectedEvent: String?,
    onEvent: (String?) -> Unit,
    dayFormat: SimpleDateFormat
) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (events.size > 1) {
            LazyRow(contentPadding = PaddingValues(start = 28.dp, end = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { PillChip("All events", selectedEvent == null, Rose) { onEvent(null) } }
                items(events) { e -> PillChip(e, selectedEvent == e, Rose) { onEvent(e) } }
            }
        }
        if (days.size > 1) {
            LazyRow(contentPadding = PaddingValues(start = 28.dp, end = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { PillChip("All dates", selectedDay == ALL_DATES, Blush) { onDay(ALL_DATES) } }
                items(days) { d -> PillChip(dayFormat.format(java.util.Date(d)), selectedDay == d, Blush) { onDay(d) } }
            }
        }
        LazyRow(contentPadding = PaddingValues(start = 28.dp, end = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(StatusFilter.values().toList()) { f ->
                val tone = when (f) {
                    StatusFilter.ALL -> Rose
                    StatusFilter.UPCOMING -> Plum
                    StatusFilter.ONGOING -> Mauve
                    StatusFilter.COMPLETED -> Blush
                }
                PillChip(f.label, status == f, tone) { onStatus(f) }
            }
        }
    }
}

@Composable
private fun PillChip(label: String, selected: Boolean, tone: JournalTone, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) tone.mid else Color.White.copy(alpha = 0.75f), label = "pillBg")
    Box(
        Modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, tone.deep.copy(alpha = if (selected) 1f else 0.45f), CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = Ink,
            maxLines = 1
        )
    }
}

// ───────────────────────── Section markers ─────────────────────────

@Composable
fun DateTag(label: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "✦ $label",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Ink,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.verticalGradient(listOf(Blush.light, Blush.mid)))
                .border(1.dp, Blush.deep, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
        Box(
            Modifier.weight(1f).height(1.dp).padding(horizontal = 10.dp).drawBehind {
                drawLine(
                    color = Rose.deep.copy(alpha = 0.4f),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            }
        )
        Text(
            if (count == 1) "1 activity" else "$count activities",
            style = MaterialTheme.typography.labelMedium,
            color = InkSoft
        )
    }
}

@Composable
fun ParallelNote(count: Int, time: String?) {
    Text(
        "$count sessions at the same time" + if (time != null) " · from $time" else "",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = Ink,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Plum.soft)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

// ───────────────────────── Activity card ─────────────────────────

@Composable
private fun StatusSticker(status: ProgramStatus) {
    val ongoing = status == ProgramStatus.ONGOING
    val bg = when (status) {
        ProgramStatus.UPCOMING -> Plum.mid
        ProgramStatus.ONGOING -> InkSoft
        ProgramStatus.COMPLETED -> Blush.mid
    }
    Text(
        (if (ongoing) "● " else "") + status.label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = if (ongoing) Color.White else Ink,
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

@Composable
private fun InfoLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = InkSoft, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RoundAction(
    icon: ImageVector,
    description: String,
    container: Color,
    tint: Color,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(container, label = "actionBg")
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = description, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(bg).border(1.dp, Ink.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun ConflictNote(conflicts: List<UiActivity>, timeFormat: SimpleDateFormat, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Blush.soft)
            .border(1.5.dp, JournalPalette.Accent, shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = JournalPalette.Accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Schedule clash", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = Ink)
        }
        conflicts.forEach {
            Text("${it.title} · ${it.timeRange(timeFormat)}", style = MaterialTheme.typography.bodySmall, color = Ink)
        }
    }
}

@Composable
fun ActivityCard(
    activity: UiActivity,
    status: ProgramStatus,
    mode: CardMode,
    isAdded: Boolean,
    conflicts: List<UiActivity>,
    timeFormat: SimpleDateFormat,
    onClick: () -> Unit,
    onAdd: () -> Unit,
    onRemove: () -> Unit
) {
    val tone = when (status) {
        ProgramStatus.UPCOMING -> Plum
        ProgramStatus.ONGOING -> Mauve
        ProgramStatus.COMPLETED -> Blush
    }
    val hasConflict = conflicts.isNotEmpty()
    val shape = RoundedCornerShape(22.dp)

    Column(
        Modifier
            .fillMaxWidth()
            .alpha(if (status == ProgramStatus.COMPLETED) 0.78f else 1f)
            .shadow(4.dp, shape, ambientColor = Rose.deep.copy(alpha = 0.22f), spotColor = Rose.deep.copy(alpha = 0.22f))
            .clip(shape)
            .background(tone.cardBrush)
            .border(
                width = if (hasConflict) 2.dp else 1.dp,
                color = if (hasConflict) JournalPalette.Accent else tone.deep.copy(alpha = 0.6f),
                shape = shape
            )
            .stitched(tone.deep.copy(alpha = 0.7f))
            .clickable(onClickLabel = "Open details", onClick = onClick)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            // time stamp
            Column(
                Modifier
                    .width(66.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.7f))
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val start = activity.startMillis?.let { timeFormat.format(java.util.Date(it)) } ?: "TBA"
                Text(start, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = Ink, textAlign = TextAlign.Center)
                activity.endMillis?.let {
                    Text("to", style = MaterialTheme.typography.labelSmall, color = InkSoft)
                    Text(timeFormat.format(java.util.Date(it)), style = MaterialTheme.typography.labelSmall, color = InkSoft, textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    activity.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!activity.description.isNullOrBlank()) {
                    Text(
                        activity.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                InfoLine(Icons.Default.LocationOn, activity.venue)
                if (!activity.speaker.isNullOrBlank()) InfoLine(Icons.Default.Person, activity.speaker)
            }
            Spacer(Modifier.width(4.dp))
            when {
                mode == CardMode.MINE ->
                    RoundAction(Icons.Default.Delete, "Remove from My Program", Color.White, JournalPalette.Accent, onRemove)
                isAdded ->
                    RoundAction(Icons.Default.Check, "Added to My Program", InkSoft, Color.White, onAdd)
                else ->
                    RoundAction(Icons.Default.Add, "Add to My Program", Rose.deep, Ink, onAdd)
            }
        }
        Row(
            Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusSticker(status)
            if (!activity.eventName.isNullOrBlank()) {
                Text(
                    activity.eventName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(CircleShape)
                        .background(Rose.soft)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
        if (hasConflict) ConflictNote(conflicts, timeFormat, Modifier.padding(top = 10.dp))
    }
}

// ───────────────────────── Banners and message states ─────────────────────────

@Composable
fun NoticeBanner(text: String, tone: JournalTone, icon: ImageVector = Icons.Default.Info, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .padding(start = 28.dp, end = 14.dp, top = 10.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(tone.soft)
            .border(1.dp, tone.deep, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = Ink)
    }
}

@Composable
fun JournalMessage(
    mark: String,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier.fillMaxSize().padding(start = 40.dp, end = 28.dp, top = 24.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(mark, style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = InkSoft, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = Rose.mid, contentColor = Ink)
            ) { Text(actionLabel, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Placeholder cards shown while the official schedule is loading. */
@Composable
fun ProgramSkeleton() {
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "skeletonAlpha"
    )
    Column(
        Modifier.fillMaxSize().padding(start = 28.dp, end = 14.dp, top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(4) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .alpha(pulse)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Plum.soft)
            )
        }
    }
}

// ───────────────────────── Details sheet ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityDetailSheet(
    activity: UiActivity,
    status: ProgramStatus,
    isAdded: Boolean,
    conflicts: List<UiActivity>,
    dayLabel: String,
    timeFormat: SimpleDateFormat,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Cream) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusSticker(status)
                if (!activity.eventName.isNullOrBlank()) {
                    Text(
                        activity.eventName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                        modifier = Modifier.clip(CircleShape).background(Rose.soft).padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
            Text(activity.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Ink)
            InfoLine(Icons.Default.DateRange, "$dayLabel · ${activity.timeRange(timeFormat)}")
            InfoLine(Icons.Default.LocationOn, activity.venue)
            if (!activity.speaker.isNullOrBlank()) InfoLine(Icons.Default.Person, "Speaker: ${activity.speaker}")
            if (!activity.description.isNullOrBlank()) {
                Text(activity.description, style = MaterialTheme.typography.bodyMedium, color = Ink)
            }
            if (conflicts.isNotEmpty()) ConflictNote(conflicts, timeFormat)
            Spacer(Modifier.height(4.dp))
            if (isAdded) {
                OutlinedButton(
                    onClick = onRemove,
                    modifier = Modifier.fillMaxWidth(),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Rose.deep)
                ) { Text("Remove from My Program", color = Ink, fontWeight = FontWeight.Bold) }
            } else {
                Button(
                    onClick = onAdd,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Rose.mid, contentColor = Ink),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Rose.deep)
                ) { Text("Add to My Program", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

// ───────────────────────── Screen ─────────────────────────

@Composable
fun ProgramScreen(vm: ProgramViewModel = viewModel()) {
    // ── Data ─────────────────────────────────────────────────────────────
    val rawActivities by vm.activities.collectAsState()
    val error by vm.error.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val selectedIds by vm.selectedIds.collectAsState()
    val syncError by vm.syncError.collectAsState()
    val online = rememberIsOnline()

    // Refresh Upcoming / Ongoing / Completed twice a minute.
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }

    val activities = remember(rawActivities) { rawActivities.map { (docId, a) -> toUiActivity(docId, a) } }

    // ── UI state ─────────────────────────────────────────────────────────
    var tab by rememberSaveable { mutableStateOf(0) } // 0 = Full Program, 1 = My Program
    var dayFilter by rememberSaveable { mutableStateOf(ALL_DATES) }
    var statusFilter by rememberSaveable { mutableStateOf(StatusFilter.ALL) }
    var eventFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }

    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val chipDayFormat = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val sheetDayFormat = remember { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()) }

    // ── Derived ──────────────────────────────────────────────────────────
    val byId = remember(activities) { activities.associateBy { it.id } }
    val selected = remember(activities, selectedIds) { activities.filter { it.id in selectedIds } }
    val conflicts = remember(selected) { computeConflicts(selected) }
    val conflictPairs = conflicts.values.sumOf { it.size } / 2
    val days = remember(activities) {
        activities.mapNotNull { it.startMillis?.let(::dayStartOf) }.distinct().sorted()
    }
    val events = remember(activities) { activities.mapNotNull { it.eventName }.distinct().sorted() }

    LaunchedEffect(days) { if (dayFilter != ALL_DATES && dayFilter !in days) dayFilter = ALL_DATES }
    LaunchedEffect(events) { if (eventFilter != null && eventFilter !in events) eventFilter = null }

    val source = if (tab == 0) activities else selected
    val visible = remember(source, dayFilter, statusFilter, eventFilter, now) {
        source.filter { a ->
            (dayFilter == ALL_DATES || (a.startMillis?.let(::dayStartOf) ?: NO_DATE) == dayFilter) &&
                    statusFilter.matches(a.statusAt(now)) &&
                    (eventFilter == null || a.eventName == eventFilter)
        }
    }
    val groups = remember(visible) { buildDayGroups(visible) }

    // ── Feedback + actions ───────────────────────────────────────────────
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun toast(message: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(message, actionLabel)
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }

    fun addActivity(a: UiActivity) {
        if (a.id in selectedIds) {
            toast("Already in My Program")
            return
        }
        val clashes = selected.filter { a.overlaps(it) }
        vm.addToMyProgram(a.id)
        toast(
            if (clashes.isEmpty()) "Added “${a.title}” to My Program"
            else "Added, but it overlaps with “${clashes.first().title}”" +
                    if (clashes.size > 1) " and ${clashes.size - 1} more" else ""
        )
    }

    fun removeActivity(a: UiActivity) {
        vm.removeFromMyProgram(a.id)
        toast("Removed “${a.title}” from My Program", "Undo") { vm.addToMyProgram(a.id) }
    }

    // ── Layout ───────────────────────────────────────────────────────────
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(JournalPalette.Plum.light, JournalPalette.Blush.light, JournalPalette.Rose.soft)
                )
            )
    ) {
        Column(Modifier.fillMaxSize()) {
            ProgramHeader(savedCount = selected.size)
            FolderTabs(selectedTab = tab, savedCount = selected.size, onSelect = { tab = it })

            FolderBody(selectedTab = tab, modifier = Modifier.weight(1f)) {
                // Banners
                if (!online) {
                    NoticeBanner(
                        "You’re offline. Showing the schedule saved on this phone; changes sync when you reconnect.",
                        JournalPalette.Blush
                    )
                }
                if (error != null && activities.isNotEmpty()) {
                    NoticeBanner("The official schedule could not be refreshed. Showing the last version.", JournalPalette.Blush)
                }
                if (tab == 1 && syncError != null) {
                    NoticeBanner(syncError ?: "", JournalPalette.Rose, Icons.Default.Warning)
                }
                if (tab == 1 && conflictPairs > 0) {
                    NoticeBanner(
                        if (conflictPairs == 1) "1 schedule clash in My Program. Check the flagged cards and choose what to attend."
                        else "$conflictPairs schedule clashes in My Program. Check the flagged cards and choose what to attend.",
                        JournalPalette.Rose,
                        Icons.Default.Warning
                    )
                }

                val showFilters = activities.isNotEmpty() && (tab == 0 || selected.isNotEmpty())
                if (showFilters) {
                    FilterStrip(
                        days = days,
                        selectedDay = dayFilter,
                        onDay = { dayFilter = it },
                        status = statusFilter,
                        onStatus = { statusFilter = it },
                        events = events,
                        selectedEvent = eventFilter,
                        onEvent = { eventFilter = it },
                        dayFormat = chipDayFormat
                    )
                }

                when {
                    activities.isEmpty() && error != null ->
                        JournalMessage(
                            mark = "☁",
                            title = "Schedule not available",
                            body = error ?: "The program could not be loaded. Check your connection and reopen this tab."
                        )

                    isLoading -> ProgramSkeleton()

                    tab == 0 && activities.isEmpty() ->
                        JournalMessage(
                            mark = "✧",
                            title = "No activities yet",
                            body = "The organizers haven’t published the program. Check back soon."
                        )

                    tab == 1 && selected.isEmpty() ->
                        JournalMessage(
                            mark = "🐰",
                            title = "My Program is empty",
                            body = "Browse the Full Program and tap + on the activities you want to attend.",
                            actionLabel = "Browse Full Program",
                            onAction = { tab = 0 }
                        )

                    visible.isEmpty() ->
                        JournalMessage(
                            mark = "✦",
                            title = "Nothing matches these filters",
                            body = "Try a different date or status.",
                            actionLabel = "Clear filters",
                            onAction = {
                                dayFilter = ALL_DATES
                                statusFilter = StatusFilter.ALL
                                eventFilter = null
                            }
                        )

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 28.dp, end = 14.dp, top = 10.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        groups.forEach { day ->
                            item(key = "day-${day.dayKey}") { DateTag(day.label, day.count) }
                            day.slots.forEach { slot ->
                                if (slot.items.size > 1) {
                                    item(key = "slot-${day.dayKey}-${slot.startMillis}") {
                                        ParallelNote(
                                            count = slot.items.size,
                                            time = slot.startMillis?.let { timeFormat.format(Date(it)) }
                                        )
                                    }
                                }
                                items(slot.items) { a ->
                                    ActivityCard(
                                        activity = a,
                                        status = a.statusAt(now),
                                        mode = if (tab == 0) CardMode.FULL else CardMode.MINE,
                                        isAdded = a.id in selectedIds,
                                        conflicts = conflicts[a.id].orEmpty(),
                                        timeFormat = timeFormat,
                                        onClick = { detailId = a.id },
                                        onAdd = { addActivity(a) },
                                        onRemove = { removeActivity(a) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
        )
    }

    // ── Details sheet ────────────────────────────────────────────────────
    val detail = detailId?.let { byId[it] }
    if (detail != null) {
        ActivityDetailSheet(
            activity = detail,
            status = detail.statusAt(now),
            isAdded = detail.id in selectedIds,
            conflicts = conflicts[detail.id].orEmpty(),
            dayLabel = detail.startMillis?.let { sheetDayFormat.format(Date(it)) } ?: "Date to be announced",
            timeFormat = timeFormat,
            onAdd = { addActivity(detail) },
            onRemove = { removeActivity(detail); detailId = null },
            onDismiss = { detailId = null }
        )
    } else if (detailId != null) {
        // The activity was removed from the official program while its sheet was open.
        LaunchedEffect(detailId) { detailId = null }
    }
}