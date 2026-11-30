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

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width

import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.meeticulous.data.EventActivity
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.JournalTone
import androidx.compose.ui.layout.onSizeChanged
import com.example.meeticulous.viewmodel.JoinedEvent
import com.example.meeticulous.viewmodel.ProgramViewModel
import com.example.meeticulous.viewmodel.SessionState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.launch

// ───────────────────────── Models & schedule logic ─────────────────────────

enum class ProgramStatus(val label: String) {
    UPCOMING("Upcoming"),
    ONGOING("Ongoing"),
    COMPLETED("Completed")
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
        .associateBy({ it.id }, { activity -> selected.filter { activity.overlaps(it) } })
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
    eventName = null,
)

const val NO_DATE = Long.MAX_VALUE

data class SlotGroup(val startMillis: Long?, val items: List<UiActivity>)

data class DayGroup(val dayKey: Long, val label: String, val slots: List<SlotGroup>) {
    val count: Int get() = slots.sumOf { (_, items) -> items.size }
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
        compareBy(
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
private val Title = JournalPalette.Title
private val CardFill = JournalPalette.Card
private val Rose = JournalPalette.Rose
private val Blush = JournalPalette.Blush
private val Mauve = JournalPalette.Mauve
private val Plum = JournalPalette.Plum

enum class CardMode { FULL, MINE, ADMIN }

// ───────────────────────── Paper details ─────────────────────────

/** Dashed "stitching" just inside a rounded shape. Place after .background() so it draws on top. */
fun Modifier.stitched(color: Color, corner: Dp = 22.dp, inset: Dp = 5.dp): Modifier = drawBehind {
    val i = inset.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(i, i),
        size = Size(size.width - (2 * i), size.height - (2 * i)),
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
    var online by remember { mutableStateOf(runCatching { cm?.isOnlineNow() ?: true }.getOrDefault(defaultValue = true)) }
    DisposableEffect(cm) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { online = true }
            override fun onLost(network: Network) { online = runCatching { cm?.isOnlineNow() ?: true }.getOrDefault(defaultValue = true) }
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
                "Program Flow",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Title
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
                .background(Rose.fill)
                .border(1.dp, Rose.deep.copy(alpha = 0.6f), CircleShape)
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
            .background(if (selected) tone.fill else tone.fill.copy(alpha = 0.55f))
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
            .background(tone.fill)
            .border(1.dp, tone.deep.copy(alpha = 0.55f), shape)
            .binderHoles()
    ) { content() }
}

// ───────────────────────── Remove confirmation ─────────────────────────

@Composable
private fun ConfirmRemoveDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val buttonShape = RoundedCornerShape(12.dp)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(CardFill)
                .border(1.dp, Rose.deep.copy(alpha = 0.4f), shape)
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Rose.fill)
                    .border(1.dp, Rose.deep.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = JournalPalette.Accent, modifier = Modifier.size(22.dp))
            }
            Text(
                "Remove from My Program?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Title,
                textAlign = TextAlign.Center
            )
            Text(
                "“$title” will be taken out of your schedule. You can add it back anytime from the Full Program.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSoft,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = buttonShape,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Title),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Rose.deep)
                ) { Text("Cancel", fontWeight = FontWeight.Bold) }
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    shape = buttonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Title, contentColor = CardFill)
                ) { Text("Remove", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

// ───────────────────────── Filters ─────────────────────────

// Filters are multi-select. An empty set means "no filter" (show everything).
internal val LongSetSaver = listSaver<Set<Long>, Long>(save = { it.toList() }) { it.toSet() }
internal val StatusSetSaver = listSaver(
    save = { set -> set.map { it.name } }
) { names -> names.asSequence().map { ProgramStatus.valueOf(it) }.toSet() }

private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item

/** "Events" -> nothing picked, "Day 1" -> one picked, "Events · 3" -> several picked. */
private fun filterTitle(base: String, picked: List<String>): String = when (picked.size) {
    0 -> base
    1 -> picked[0]
    else -> "$base · ${picked.size}"
}

private fun statusTone(status: ProgramStatus): JournalTone = when (status) {
    ProgramStatus.UPCOMING -> Plum
    ProgramStatus.ONGOING -> Mauve
    ProgramStatus.COMPLETED -> Blush
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProgramFilterStrip(
    days: List<Long>,
    selectedDays: Set<Long>,
    onDays: (Set<Long>) -> Unit,
    statuses: Set<ProgramStatus>,
    onStatuses: (Set<ProgramStatus>) -> Unit,
    joined: List<JoinedEvent> = emptyList(),
    eventOptions: List<Pair<String, String>>? = null,
    shownEventIds: Set<String>,
    onToggleEvent: (String) -> Unit,
    onShowAllEvents: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    filterPadding: PaddingValues = PaddingValues(start = 28.dp, end = 14.dp, top = 12.dp),
    showActivityFilters: Boolean = true,
    showSingleDayCalendar: Boolean = false
) {
    val options = eventOptions ?: joined.map { it.eventId to it.name }
    val today = remember { dayStartOf(System.currentTimeMillis()) }
    var showFilterSheet by remember { mutableStateOf(false) }
    val hasActiveFilters = selectedDays.isNotEmpty() || statuses.isNotEmpty() || shownEventIds.isNotEmpty()
    var eventsExpanded by remember { mutableStateOf(false) }
    var statusExpanded by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(filterPadding)
            .height(52.dp)
            .clip(CircleShape)
            .background(CardFill)
            .border(1.dp, Rose.deep.copy(alpha = 0.5f), CircleShape)
            .padding(start = 14.dp, end = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = InkSoft, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text("Search activities", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Title),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Rose.deep)
                .clickable(role = Role.Button) { showFilterSheet = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Tune, contentDescription = "Open program filters", tint = Color.White, modifier = Modifier.size(21.dp))
            if (hasActiveFilters) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(Plum.deep)
                        .border(1.dp, CardFill, CircleShape)
                )
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }, containerColor = Cream) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Program filters", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Title)
                    Text(
                        "Clear all",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = InkSoft,
                        modifier = Modifier.clickable {
                            onDays(emptySet())
                            onStatuses(emptySet())
                            onShowAllEvents()
                            onQueryChange("")
                        }.padding(8.dp)
                    )
                }

                if (options.isNotEmpty()) {
                    FilterSectionBar(
                        title = "Events",
                        summary = if (shownEventIds.isEmpty()) "All events" else "${shownEventIds.size} selected",
                        expanded = eventsExpanded,
                        tone = Rose,
                        onClick = { eventsExpanded = !eventsExpanded }
                    )
                    if (eventsExpanded) {
                        FilterDropdownOptions(Rose) {
                            CheckRow("All events", shownEventIds.isEmpty(), Rose, onToggle = onShowAllEvents)
                            options.forEach { (id, name) ->
                                CheckRow(name.ifBlank { "Event" }, id in shownEventIds, Rose) { onToggleEvent(id) }
                            }
                        }
                    }
                }

                if (showActivityFilters) {
                    FilterSectionBar(
                        title = "Status",
                        summary = if (statuses.isEmpty()) "All statuses" else "${statuses.size} selected",
                        expanded = statusExpanded,
                        tone = Mauve,
                        onClick = { statusExpanded = !statusExpanded }
                    )
                    if (statusExpanded) {
                        FilterDropdownOptions(Mauve) {
                            ProgramStatus.entries.forEach { status ->
                                CheckRow(status.label, status in statuses, statusTone(status)) {
                                    onStatuses(statuses.toggle(status))
                                }
                            }
                        }
                    }
                }

                if (showActivityFilters && (days.size > 1 || (showSingleDayCalendar && days.isNotEmpty()))) {
                    Text("Dates", Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Title)
                    CalendarPicker(days, selectedDays, today) { onDays(selectedDays.toggle(it)) }
                    Text(
                        "Clear dates",
                        Modifier.clickable { onDays(emptySet()) }.padding(start = 20.dp, top = 2.dp, bottom = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = InkSoft
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Rose.deep, contentColor = Color.White)
                ) { Text("Done", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun FilterStrip(
    days: List<Long>,
    selectedDays: Set<Long>,
    onDays: (Set<Long>) -> Unit,
    statuses: Set<ProgramStatus>,
    onStatuses: (Set<ProgramStatus>) -> Unit,
    joined: List<JoinedEvent> = emptyList(),
    shownEventIds: Set<String>,
    onToggleEvent: (String) -> Unit,
    onShowAllEvents: () -> Unit,
    dayFormat: SimpleDateFormat,
    eventOptions: List<Pair<String, String>>? = null,
    showActivityFilters: Boolean = true
) {
    val options = eventOptions ?: joined.map { it.eventId to it.name }
    val today = remember { dayStartOf(System.currentTimeMillis()) }

    Column(Modifier.fillMaxWidth().padding(start = 28.dp, end = 14.dp, top = 12.dp)) {
        if (options.isNotEmpty()) {
            val names = options.filter { it.first in shownEventIds }.map { it.second.ifBlank { "Event" } }
            FilterDropdown(
                title = if (shownEventIds.isEmpty()) "All events" else filterTitle("Events", names),
                active = shownEventIds.isNotEmpty(),
                tone = Rose,
                modifier = Modifier.fillMaxWidth(),
                matchTriggerWidth = true
            ) { close ->
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    CheckRow("All events", shownEventIds.isEmpty(), Rose) { onShowAllEvents() }
                    options.forEach { (id, name) ->
                        CheckRow(name.ifBlank { "Event" }, id in shownEventIds, Rose) { onToggleEvent(id) }
                    }
                }
                DropdownFooter(Rose, shownEventIds.isNotEmpty(), onShowAllEvents, close)
            }
            if (showActivityFilters) Spacer(Modifier.height(8.dp))
        }

        if (showActivityFilters) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (days.size > 1) {
                    FilterDropdown(
                        title = filterTitle("Dates", selectedDays.sorted().map { dayFormat.format(Date(it)) }),
                        active = selectedDays.isNotEmpty(),
                        tone = Plum,
                        modifier = Modifier.weight(1f),
                        popupWidth = 280.dp
                    ) { close ->
                        CalendarPicker(days, selectedDays, today) { onDays(selectedDays.toggle(it)) }
                        DropdownFooter(Plum, selectedDays.isNotEmpty(), { onDays(emptySet()) }, close)
                    }
                }
                FilterDropdown(
                    title = filterTitle("Status", statuses.sortedBy { it.ordinal }.map { it.label }),
                    active = statuses.isNotEmpty(),
                    tone = Mauve,
                    modifier = Modifier.weight(1f)
                ) { close ->
                    ProgramStatus.entries.forEach { status ->
                        CheckRow(status.label, status in statuses, statusTone(status)) {
                            onStatuses(statuses.toggle(status))
                        }
                    }
                    DropdownFooter(Mauve, statuses.isNotEmpty(), { onStatuses(emptySet()) }, close)
                }
            }
        }
    }
}

private val DropdownShape = RoundedCornerShape(12.dp)

/** Opens the dropdown just under its trigger and keeps it inside the window. */
private class BelowAnchorPositionProvider(
    private val gapPx: Int,
    private val marginPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
        return IntOffset(anchorBounds.left.coerceIn(marginPx, maxX), anchorBounds.bottom + gapPx)
    }
}

/** Rectangular filter button that opens a panel of [content] beneath it. */
@Composable
private fun FilterDropdown(
    title: String,
    active: Boolean,
    tone: JournalTone,
    modifier: Modifier = Modifier,
    popupWidth: Dp = 240.dp,
    matchTriggerWidth: Boolean = false,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    var triggerWidthPx by remember { mutableIntStateOf(0) }
    val bg by animateColorAsState(if (active) tone.fill else CardFill, label = "filterBg")
    val density = LocalDensity.current
    val positioner = remember(density) {
        BelowAnchorPositionProvider(
            gapPx = with(density) { 4.dp.roundToPx() },
            marginPx = with(density) { 12.dp.roundToPx() }
        )
    }

    Box(modifier.onSizeChanged { triggerWidthPx = it.width }) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(DropdownShape)
                .background(bg)
                .border(1.dp, tone.deep.copy(alpha = if (active || open) 1f else 0.45f), DropdownShape)
                .clickable(role = Role.DropdownList) { open = !open }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) Title else Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(20.dp)
            )
        }

        if (open) {
            Popup(
                popupPositionProvider = positioner,
                onDismissRequest = { open = false },
                properties = PopupProperties(focusable = true)
            ) {
                Column(
                    Modifier
                        .width(if (matchTriggerWidth && triggerWidthPx > 0) with(density) { triggerWidthPx.toDp() } else popupWidth)
                        .clip(DropdownShape)
                        .background(JournalPalette.Card)
                        .border(1.dp, tone.deep, DropdownShape)
                ) { content { open = false } }
            }
        }
    }
}

@Composable
private fun FilterSectionBar(
    title: String,
    summary: String,
    expanded: Boolean,
    tone: JournalTone,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(
        topStart = 12.dp,
        topEnd = 12.dp,
        bottomStart = if (expanded) 0.dp else 12.dp,
        bottomEnd = if (expanded) 0.dp else 12.dp
    )
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 5.dp, bottom = if (expanded) 0.dp else 5.dp)
            .height(48.dp)
            .clip(shape)
            .background(CardFill)
            .border(1.dp, tone.deep.copy(alpha = 0.55f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.weight(1f))
        Text(summary, style = MaterialTheme.typography.labelMedium, color = InkSoft)
        Spacer(Modifier.width(6.dp))
        Icon(
            if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
            tint = tone.deep,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun FilterDropdownOptions(
    tone: JournalTone,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(shape)
            .background(CardFill)
            .border(1.dp, tone.deep.copy(alpha = 0.55f), shape),
        content = content
    )
}

@Composable
private fun JournalCheckbox(checked: Boolean, tone: JournalTone) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier
            .size(22.dp)
            .clip(shape)
            .background(if (checked) tone.fill else CardFill)
            .border(1.5.dp, tone.deep, shape),
        contentAlignment = Alignment.Center
    ) {
        if (checked) Icon(Icons.Default.Check, contentDescription = null, tint = Ink, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    tone: JournalTone,
    sublabel: String? = null,
    onToggle: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        JournalCheckbox(checked, tone)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            sublabel?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = InkSoft, maxLines = 1)
            }
        }
    }
}

@Composable
private fun DropdownFooter(tone: JournalTone, canClear: Boolean, onClear: () -> Unit, onDone: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(tone.deep.copy(alpha = 0.3f)))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            "Clear",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Ink.copy(alpha = if (canClear) 1f else 0.35f),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = canClear, onClick = onClear)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )
        val doneShape = RoundedCornerShape(10.dp)
        Text(
            "Done",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Ink,
            modifier = Modifier
                .clip(doneShape)
                .background(Rose.fill)
                .border(1.dp, Rose.deep, doneShape)
                .clickable(onClick = onDone)
                .padding(horizontal = 18.dp, vertical = 8.dp)
        )
    }
}

// ───────────────────────── Calendar date filter ─────────────────────────

private data class CalendarCell(val day: Int, val key: Long)

private fun monthStartOf(millis: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = dayStartOf(millis)
        set(Calendar.DAY_OF_MONTH, 1)
    }.timeInMillis

private fun shiftMonth(monthStart: Long, delta: Int): Long =
    Calendar.getInstance().apply {
        timeInMillis = monthStart
        add(Calendar.MONTH, delta)
    }.timeInMillis

/** Sunday-first grid for one month; leading and trailing blanks are null. */
private fun monthCells(monthStart: Long): List<CalendarCell?> {
    val cal = Calendar.getInstance().apply { timeInMillis = monthStart }
    val lead = cal[Calendar.DAY_OF_WEEK] - Calendar.SUNDAY
    val length = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val grid = MutableList<CalendarCell?>(lead) { null }
    for (d in 1..length) {
        cal[Calendar.DAY_OF_MONTH] = d
        grid.add(CalendarCell(d, dayStartOf(cal.timeInMillis)))
    }
    while (grid.size % 7 != 0) grid.add(null)
    return grid
}

/** Month calendar. Days that have activities are highlighted and tappable; tap several to pick several. */
@Composable
private fun CalendarPicker(days: List<Long>, selected: Set<Long>, today: Long, onToggle: (Long) -> Unit) {
    val daySet = remember(days) { days.toSet() }
    val firstMonth = remember(days) { monthStartOf(days.first()) }
    val lastMonth = remember(days) { monthStartOf(days.last()) }
    var month by remember {
        mutableLongStateOf(monthStartOf(selected.minOrNull() ?: days.firstOrNull { it >= today } ?: days.first()))
    }
    val monthFormat = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()) }
    val cells = remember(month) { monthCells(month) }

    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MonthArrow(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month", month > firstMonth) { month = shiftMonth(month, -1) }
            Text(
                monthFormat.format(Date(month)),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Ink
            )
            MonthArrow(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month", month < lastMonth) { month = shiftMonth(month, 1) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                Text(
                    it,
                    modifier = Modifier.width(36.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = InkSoft
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                week.forEach { cell ->
                    DayCell(
                        cell = cell,
                        hasActivities = cell != null && cell.key in daySet,
                        selected = cell != null && cell.key in selected,
                        isToday = cell != null && cell.key == today,
                        onClick = { cell?.let { onToggle(it.key) } }
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Shaded days have activities. Tap to pick one or more.",
            style = MaterialTheme.typography.labelSmall,
            color = InkSoft
        )
    }
}

@Composable
private fun MonthArrow(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = Ink.copy(alpha = if (enabled) 1f else 0.25f))
    }
}

@Composable
private fun DayCell(cell: CalendarCell?, hasActivities: Boolean, selected: Boolean, isToday: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(
                when {
                    selected -> Rose.deep
                    hasActivities -> Rose.fill
                    else -> Color.Transparent
                }
            )
            .then(if (isToday && !selected) Modifier.border(1.dp, Rose.deep, CircleShape) else Modifier)
            .then(
                if (cell != null && hasActivities)
                    Modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (cell != null) {
            Text(
                cell.day.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (hasActivities) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    selected -> JournalPalette.Card
                    hasActivities -> Ink
                    else -> Ink.copy(alpha = 0.3f)
                }
            )
        }
    }
}

// ───────────────────────── Section markers ─────────────────────────

@Composable
fun DateTag(label: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Title,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Rose.fill)
                .border(1.dp, Rose.deep.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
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
        ProgramStatus.UPCOMING -> Plum.fill
        ProgramStatus.ONGOING -> InkSoft
        ProgramStatus.COMPLETED -> Rose.fill
    }
    Text(
        (if (ongoing) "● " else "") + status.label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = if (ongoing) CardFill else Ink,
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
            .background(CardFill)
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
                    .background(tone.fill)
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val start = activity.startMillis?.let { timeFormat.format(Date(it)) } ?: "TBA"
                Text(start, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = Ink, textAlign = TextAlign.Center)
                activity.endMillis?.let {
                    Text("to", style = MaterialTheme.typography.labelSmall, color = InkSoft)
                    Text(timeFormat.format(Date(it)), style = MaterialTheme.typography.labelSmall, color = InkSoft, textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    activity.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Title,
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
                mode == CardMode.ADMIN -> Unit // organizers manage the program from the event page
                mode == CardMode.MINE ->
                    RoundAction(Icons.Default.Delete, "Remove from My Program", Rose.fill, JournalPalette.Accent, onRemove)
                isAdded ->
                    RoundAction(Icons.Default.Check, "Added to My Program", InkSoft, CardFill, onAdd)
                else ->
                    RoundAction(Icons.Default.Add, "Add to My Program", Rose.deep, CardFill, onAdd)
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
fun NoticeBanner(text: String, tone: JournalTone, modifier: Modifier = Modifier, icon: ImageVector = Icons.Default.Info) {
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
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    mark: String = "", // optional decorative symbol above the title
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier.fillMaxSize().padding(start = 40.dp, end = 28.dp, top = 24.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (mark.isNotBlank()) {
            Text(mark, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(8.dp))
        }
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
            Text(activity.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Title)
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
            delay(30.seconds)
            value = System.currentTimeMillis()
        }
    }

    // Picking an event reloads the data, and the view model briefly publishes an empty list while it
    // does. Keep the last real list on screen for that moment so the filters stay mounted (an open
    // dropdown stays open, day filters are not wiped) and the list does not flash to a skeleton.
    val settledRaw by produceState(rawActivities, rawActivities) {
        if (rawActivities.isEmpty()) delay(600.milliseconds)
        value = rawActivities
    }
    val activities = remember(settledRaw) { settledRaw.map { (docId, a) -> toUiActivity(docId, a) } }

    // Events the user joined. Same SessionState as the dashboard's event filter (empty = all events).
    val joined by SessionState.joined.collectAsState()
    val shownEventIds by SessionState.selectedEventIds.collectAsState()
    val eventOf = remember(settledRaw) { settledRaw.associate { (docId, a) -> docId to a.eventId } }

    // ── UI state ─────────────────────────────────────────────────────────
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 = Full Program, 1 = My Program
    var dayFilter by rememberSaveable(stateSaver = LongSetSaver) { mutableStateOf(emptySet()) }
    var statusFilter by rememberSaveable(stateSaver = StatusSetSaver) { mutableStateOf(emptySet()) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRemoveId by rememberSaveable { mutableStateOf<String?>(null) } // awaiting confirmation

    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val sheetDayFormat = remember { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()) }

    // ── Derived ──────────────────────────────────────────────────────────
    val byId = remember(activities) { activities.associateBy { it.id } }
    val selected = remember(activities, selectedIds) { activities.filter { it.id in selectedIds } }
    val conflicts = remember(selected) { computeConflicts(selected) }
    val conflictPairs = conflicts.values.sumOf { it.size } / 2
    val days = remember(activities) {
        activities.mapNotNull { it.startMillis?.let(::dayStartOf) }.distinct().sorted()
    }

    LaunchedEffect(days) { if (dayFilter.any { it !in days }) dayFilter = dayFilter.filter { it in days }.toSet() }

    val source = if (tab == 0) activities else selected
    val visible = remember(source, dayFilter, statusFilter, shownEventIds, eventOf, now, searchQuery) {
        val query = searchQuery.trim()
        source.filter { a ->
            (dayFilter.isEmpty() || (a.startMillis?.let(::dayStartOf) ?: NO_DATE) in dayFilter) &&
                    (statusFilter.isEmpty() || a.statusAt(now) in statusFilter) &&
                    (shownEventIds.isEmpty() || eventOf[a.id] in shownEventIds) &&
                    (query.isEmpty() || listOfNotNull(a.title, a.description, a.venue, a.speaker).any { it.contains(query, ignoreCase = true) })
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
            .background(Cream)
    ) {
        Column(Modifier.fillMaxSize()) {
            ProgramHeader(savedCount = selected.size)
            FolderTabs(selectedTab = tab, savedCount = selected.size, onSelect = { tab = it })

            FolderBody(selectedTab = tab, modifier = Modifier.weight(1f)) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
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
                    NoticeBanner(syncError ?: "", JournalPalette.Rose, icon = Icons.Default.Warning)
                }
                if (tab == 1 && conflictPairs > 0) {
                    NoticeBanner(
                        if (conflictPairs == 1) "1 schedule clash in My Program. Check the flagged cards and choose what to attend."
                        else "$conflictPairs schedule clashes in My Program. Check the flagged cards and choose what to attend.",
                        JournalPalette.Rose,
                        icon = Icons.Default.Warning
                    )
                }

                // Date/Status only make sense when there is something to filter. The Events bar stays whenever
                // the user has joined events, so an empty event (or empty My Program) never traps them there.
                val showActivityFilters = source.isNotEmpty() || isLoading
                val showFilters = showActivityFilters || joined.isNotEmpty() || shownEventIds.isNotEmpty()
                if (showFilters) {
                    UserProgramFilterStrip(
                        days = days,
                        selectedDays = dayFilter,
                        onDays = { dayFilter = it },
                        statuses = statusFilter,
                        onStatuses = { statusFilter = it },
                        joined = joined,
                        shownEventIds = shownEventIds,
                        onToggleEvent = { SessionState.toggleEvent(it) },
                        onShowAllEvents = { SessionState.showAll() },
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        showActivityFilters = showActivityFilters
                    )
                }

                when {
                    activities.isEmpty() && error != null ->
                        JournalMessage(
                            title = "Schedule not available",
                            body = error ?: "The program could not be loaded. Check your connection and reopen this tab."
                        )

                    isLoading && activities.isEmpty() -> ProgramSkeleton()

                    tab == 0 && activities.isEmpty() ->
                        JournalMessage(
                            title = "No activities yet",
                            body = "The organizers haven’t published the program. Check back soon."
                        )

                    tab == 1 && selected.isEmpty() ->
                        JournalMessage(
                            title = "My Program is empty",
                            body = "Browse the Full Program and tap + on the activities you want to attend.",
                            actionLabel = "Browse Full Program",
                            onAction = { tab = 0 }
                        )

                    visible.isEmpty() ->
                        JournalMessage(
                            title = "Nothing matches these filters",
                            body = "Try a different date or status.",
                            actionLabel = "Clear filters",
                            onAction = {
                                dayFilter = emptySet()
                                statusFilter = emptySet()
                                SessionState.showAll()
                            }
                        )

                    else -> Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 28.dp, end = 14.dp, top = 10.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        groups.forEach { day ->
                            DateTag(day.label, day.count)
                            day.slots.forEach { slot ->
                                if (slot.items.size > 1) {
                                    ParallelNote(
                                        count = slot.items.size,
                                        time = slot.startMillis?.let { timeFormat.format(Date(it)) }
                                    )
                                }
                                slot.items.forEach { a ->
                                    ActivityCard(
                                        activity = a,
                                        status = a.statusAt(now),
                                        mode = if (tab == 0) CardMode.FULL else CardMode.MINE,
                                        isAdded = a.id in selectedIds,
                                        conflicts = conflicts[a.id].orEmpty(),
                                        timeFormat = timeFormat,
                                        onClick = { detailId = a.id },
                                        onAdd = { addActivity(a) },
                                        onRemove = { pendingRemoveId = a.id }
                                    )
                                }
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
            onRemove = { pendingRemoveId = detail.id },
            onDismiss = { detailId = null }
        )
    } else if (detailId != null) {
        // The activity was removed from the official program while its sheet was open.
        LaunchedEffect(detailId) { detailId = null }
    }

    // ── Remove confirmation ──────────────────────────────────────────────
    val pending = pendingRemoveId?.let { byId[it] }
    if (pending != null) {
        ConfirmRemoveDialog(
            title = pending.title,
            onConfirm = {
                removeActivity(pending)
                if (detailId == pending.id) detailId = null
                pendingRemoveId = null
            },
            onDismiss = { pendingRemoveId = null }
        )
    } else if (pendingRemoveId != null) {
        LaunchedEffect(pendingRemoveId) { pendingRemoveId = null }
    }
}