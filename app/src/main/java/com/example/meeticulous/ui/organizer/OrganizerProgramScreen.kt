package com.example.meeticulous.ui.organizer

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.data.EventInfo
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.JournalTone
import com.example.meeticulous.ui.user.ActivityCard
import com.example.meeticulous.ui.user.CardMode
import com.example.meeticulous.ui.user.DateTag
import com.example.meeticulous.ui.user.UserProgramFilterStrip
import com.example.meeticulous.ui.user.FolderBody
import com.example.meeticulous.ui.user.JournalMessage
import com.example.meeticulous.ui.user.LongSetSaver
import com.example.meeticulous.ui.user.NO_DATE
import com.example.meeticulous.ui.user.NoticeBanner
import com.example.meeticulous.ui.user.ProgramStatus
import com.example.meeticulous.ui.user.StatusSetSaver
import com.example.meeticulous.ui.user.UiActivity
import com.example.meeticulous.ui.user.dayStartOf
import com.example.meeticulous.ui.user.toUiActivity
import com.example.meeticulous.viewmodel.OrganizerProgramViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

private val Ink = JournalPalette.Ink
private val InkSoft = JournalPalette.InkSoft
private val Title = JournalPalette.Title
private val Cream = JournalPalette.Cream
private val CardFill = JournalPalette.Card
private val Rose = JournalPalette.Rose
private val Plum = JournalPalette.Plum

private val StringSetSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })

/**
 * Program tab for the organizer side.
 * Tab 0, Full Program: one continuous schedule of every activity across the organizer's events,
 *   filterable (event, date, status) and sortable by date. Each card names its event.
 * Tab 1, My Events: quick access to the events they own. Tapping one opens that event's page,
 *   where its program flow is managed.
 */
@Composable
fun OrganizerProgramScreen(
    owned: List<EventInfo>,
    collaborated: List<EventInfo> = emptyList(),
    onOpenEvent: (String) -> Unit,
    onCreate: () -> Unit,
    vm: OrganizerProgramViewModel = viewModel()
) {
    val handledEvents = remember(owned, collaborated) { (owned + collaborated).distinctBy { it.id } }
    val ownedIds = remember(handledEvents) { handledEvents.map { it.id } }
    LaunchedEffect(ownedIds) { vm.attach(ownedIds) }

    val raw by vm.activities.collectAsState()
    val error by vm.error.collectAsState()

    // Refresh Upcoming / Ongoing / Completed twice a minute (same as the attendee screen).
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000.milliseconds)
            value = System.currentTimeMillis()
        }
    }

    // UI state lives here so it survives switching tabs.
    var tab by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) } // 0 = Full Program, 1 = My Events
    var dayFilter by rememberSaveable(stateSaver = LongSetSaver) { mutableStateOf(emptySet()) }
    var statusFilter by rememberSaveable(stateSaver = StatusSetSaver) { mutableStateOf(emptySet()) }
    var eventFilter by rememberSaveable(stateSaver = StringSetSaver) { mutableStateOf(emptySet()) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var earliestFirst by rememberSaveable { mutableStateOf(true) }

    // Ids are prefixed with the event id so two events can never collide in the merged list.
    val eventNames = remember(handledEvents) { handledEvents.associate { it.id to it.name.ifBlank { "Untitled event" } } }
    val eventOf = remember(raw) { raw.associate { (docId, a) -> "${a.eventId}/$docId" to a.eventId } }
    val activities = remember(raw, eventNames) {
        raw.map { (docId, a) ->
            toUiActivity("${a.eventId}/$docId", a).copy(eventName = eventNames[a.eventId])
        }
    }
    val eventOptions = remember(handledEvents) {
        handledEvents.sortedBy { it.date?.toDate()?.time ?: Long.MAX_VALUE }
            .map { it.id to it.name.ifBlank { "Untitled event" } }
    }
    val activityCounts = remember(raw) { raw.groupingBy { (_, a) -> a.eventId }.eachCount() }

    val days = remember(activities) {
        activities.mapNotNull { it.startMillis?.let(::dayStartOf) }.distinct().sorted()
    }
    LaunchedEffect(days) { if (dayFilter.any { it !in days }) dayFilter = dayFilter.filter { it in days }.toSet() }
    LaunchedEffect(ownedIds) { if (eventFilter.any { it !in ownedIds }) eventFilter = eventFilter.filter { it in ownedIds }.toSet() }

    // One flat list: filter, then sort by date. Undated activities always sit at the end.
    val visible = remember(activities, dayFilter, statusFilter, eventFilter, eventOf, now, earliestFirst, searchQuery) {
        val query = searchQuery.trim()
        val filtered = activities.filter { a ->
            (dayFilter.isEmpty() || (a.startMillis?.let(::dayStartOf) ?: NO_DATE) in dayFilter) &&
                    (statusFilter.isEmpty() || a.statusAt(now) in statusFilter) &&
                    (eventFilter.isEmpty() || eventOf[a.id] in eventFilter) &&
                    (query.isEmpty() || listOfNotNull(a.title, a.description, a.venue, a.speaker, a.eventName).any { it.contains(query, ignoreCase = true) })
        }
        val byTime = compareBy<UiActivity>({ it.startMillis ?: 0L }, { it.title.lowercase() })
        val dated = filtered.filter { it.startMillis != null }
            .sortedWith(if (earliestFirst) byTime else byTime.reversed())
        val undated = filtered.filter { it.startMillis == null }.sortedBy { it.title.lowercase() }
        dated + undated
    }

    Box(Modifier.fillMaxSize().background(Cream)) {
        Column(Modifier.fillMaxSize()) {
            Header(eventCount = handledEvents.size)
            Tabs(selectedTab = tab, eventCount = handledEvents.size, onSelect = { tab = it })
            FolderBody(selectedTab = tab, modifier = Modifier.weight(1f)) {
                if (tab == 0) {
                    FullProgramContent(
                        ownedCount = handledEvents.size,
                        totalActivities = activities.size,
                        visible = visible,
                        days = days,
                        eventOptions = eventOptions,
                        eventOf = eventOf,
                        now = now,
                        error = error,
                        dayFilter = dayFilter,
                        onDays = { dayFilter = it },
                        statusFilter = statusFilter,
                        onStatuses = { statusFilter = it },
                        eventFilter = eventFilter,
                        onToggleEvent = { id -> eventFilter = if (id in eventFilter) eventFilter - id else eventFilter + id },
                        onAllEvents = { eventFilter = emptySet() },
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        earliestFirst = earliestFirst,
                        onSortChange = { earliestFirst = it },
                        onClearFilters = {
                            dayFilter = emptySet()
                            statusFilter = emptySet()
                            eventFilter = emptySet()
                        },
                        onOpenEvent = onOpenEvent,
                        onCreate = onCreate,
                        onGoToMyEvents = { tab = 1 }
                    )
                } else {
                    MyEventsContent(owned, collaborated, activityCounts, onOpenEvent)
                }
            }
        }
        if (tab == 1) CreateEventFab(onCreate, Modifier.align(Alignment.BottomEnd))
    }
}

// ── Full Program ─────────────────────────────────────────────────────────────

@Composable
private fun FullProgramContent(
    ownedCount: Int,
    totalActivities: Int,
    visible: List<UiActivity>,
    days: List<Long>,
    eventOptions: List<Pair<String, String>>,
    eventOf: Map<String, String>,
    now: Long,
    error: String?,
    dayFilter: Set<Long>,
    onDays: (Set<Long>) -> Unit,
    statusFilter: Set<ProgramStatus>,
    onStatuses: (Set<ProgramStatus>) -> Unit,
    eventFilter: Set<String>,
    onToggleEvent: (String) -> Unit,
    onAllEvents: () -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    earliestFirst: Boolean,
    onSortChange: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onCreate: () -> Unit,
    onGoToMyEvents: () -> Unit
) {
    val labelFormat = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        error?.let { NoticeBanner(it, Rose, icon = Icons.Default.Warning) }

        when {
            ownedCount == 0 -> JournalMessage(
                mark = "📓",
                title = "No events yet",
                body = "Create an event to start building its program.",
                actionLabel = "Create an event",
                onAction = onCreate
            )

            totalActivities == 0 -> JournalMessage(
                mark = "🗒️",
                title = "No activities yet",
                body = "Open one of your events to add its program.",
                actionLabel = "Go to My Events",
                onAction = onGoToMyEvents
            )

            else -> {
                UserProgramFilterStrip(
                    days = days,
                    selectedDays = dayFilter,
                    onDays = onDays,
                    statuses = statusFilter,
                    onStatuses = onStatuses,
                    shownEventIds = eventFilter,
                    onToggleEvent = onToggleEvent,
                    onShowAllEvents = onAllEvents,
                    eventOptions = eventOptions,
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange
                )
                ResultsBar(count = visible.size, earliestFirst = earliestFirst, onSortChange = onSortChange)
                if (visible.isEmpty()) {
                    JournalMessage(
                        mark = "🔍",
                        title = "Nothing matches these filters",
                        body = "Try a different event, date or status.",
                        actionLabel = "Clear filters",
                        onAction = onClearFilters
                    )
                } else {
                    // `visible` is already sorted, so grouping by day keeps the chosen order.
                    val groups = remember(visible) {
                        visible.groupBy { it.startMillis?.let(::dayStartOf) ?: NO_DATE }
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(start = 28.dp, end = 14.dp, top = 8.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        groups.forEach { (day, list) ->
                            DateTag(
                                label = if (day == NO_DATE) "Date to be announced" else labelFormat.format(Date(day)),
                                count = list.size
                            )
                            list.forEach { a ->
                                ActivityCard(
                                    activity = a,
                                    status = a.statusAt(now),
                                    mode = CardMode.ADMIN,
                                    isAdded = false,
                                    conflicts = emptyList(),
                                    timeFormat = timeFormat,
                                    onClick = { eventOf[a.id]?.let(onOpenEvent) },
                                    onAdd = {},
                                    onRemove = {}
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── My Events ────────────────────────────────────────────────────────────────

@Composable
private fun MyEventsContent(
    owned: List<EventInfo>,
    collaborated: List<EventInfo>,
    activityCounts: Map<String, Int>,
    onOpenEvent: (String) -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    val shape = RoundedCornerShape(14.dp)
    val joinedEvents = remember(owned, collaborated) {
        collaborated.filter { joined -> owned.none { it.id == joined.id } }
    }
    val allEvents = remember(owned, joinedEvents) { owned.map { it to false } + joinedEvents.map { it to true } }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 32.dp, end = 16.dp, top = 16.dp, bottom = 96.dp), // bottom room so the FAB never covers the last card
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (allEvents.isEmpty()) {
            Text("You haven't created or joined any events yet. Tap + to create one.", color = Ink)
        } else {
            allEvents.forEach { (e, isCollaborator) ->
                val date = e.date?.toDate()
                val count = activityCounts[e.id] ?: 0
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(CardFill)
                        .border(1.dp, Title.copy(alpha = 0.25f), shape)
                        .clickable(onClickLabel = "Open event page") { onOpenEvent(e.id) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            e.name.ifBlank { "Untitled event" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Title
                        )
                        if (date != null) Text(dateFormat.format(date), style = MaterialTheme.typography.bodySmall, color = InkSoft)
                        if (e.venue.isNotBlank()) Text(e.venue, style = MaterialTheme.typography.bodySmall, color = InkSoft)
                        Text(if (isCollaborator) "Collaborator" else "You own this event", style = MaterialTheme.typography.labelSmall, color = InkSoft)
                        Text(
                            when (count) {
                                0 -> "No activities yet"
                                1 -> "1 activity"
                                else -> "$count activities"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Ink
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Ink, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

// ── Header, tabs, button ─────────────────────────────────────────────────────

@Composable
private fun Header(eventCount: Int) {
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
                "Build and edit the program of your events",
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft
            )
        }
        Text(
            if (eventCount == 1) "1 event" else "$eventCount events",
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

/** Tab 0 = Full Program (plum folder), tab 1 = My Events (rose folder). Same look as the attendee tabs. */
@Composable
private fun Tabs(selectedTab: Int, eventCount: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Tab("Full Program", Plum, selectedTab == 0, Modifier.weight(1f)) { onSelect(0) }
        Tab("My Events · $eventCount", Rose, selectedTab == 1, Modifier.weight(1f)) { onSelect(1) }
    }
}

@Composable
private fun Tab(label: String, tone: JournalTone, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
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

/** Floating "+" at the lower right of My Events; opens the existing create-event flow. */
@Composable
private fun CreateEventFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier.padding(16.dp).border(1.5.dp, Rose.deep, shape),
        shape = shape,
        containerColor = Rose.mid,
        contentColor = Ink
    ) { Icon(Icons.Default.Add, contentDescription = "Create an event") }
}

/**
 * Activity count on the left; on the right a two-way date order switch (Earliest | Latest).
 * The count takes one third of the row and the switch the other two thirds, so neither label is squeezed.
 */
@Composable
private fun ResultsBar(count: Int, earliestFirst: Boolean, onSortChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 28.dp, end = 14.dp, top = 2.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            if (count == 1) "1 activity" else "$count activities",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = InkSoft,
            maxLines = 1
        )
        // The switch gets two thirds of the row so both labels breathe.
        SortSwitch(earliestFirst = earliestFirst, onChange = onSortChange, modifier = Modifier.weight(2f))
    }
}

/** Both date orders visible at once; the active one is filled. */
@Composable
private fun SortSwitch(earliestFirst: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .height(40.dp)
            .clip(shape)
            .background(CardFill)
            .border(1.dp, Plum.deep.copy(alpha = 0.45f), shape)
    ) {
        SortSegment("Earliest", Icons.Default.KeyboardArrowUp, earliestFirst, { onChange(true) }, Modifier.weight(1f))
        SortSegment("Latest", Icons.Default.KeyboardArrowDown, !earliestFirst, { onChange(false) }, Modifier.weight(1f))
    }
}

@Composable
private fun SortSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .fillMaxHeight()
            .then(if (selected) Modifier.background(Rose.mid) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = Ink, modifier = Modifier.size(18.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = Ink,
            maxLines = 1
        )
    }
}