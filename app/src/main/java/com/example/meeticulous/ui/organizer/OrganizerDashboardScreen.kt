package com.example.meeticulous.ui.organizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.data.EventInfo
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.user.NoticeBanner
import com.example.meeticulous.ui.user.UiActivity
import com.example.meeticulous.ui.user.toUiActivity
import com.example.meeticulous.viewmodel.OrganizerProgramViewModel
import com.example.meeticulous.viewmodel.ProfileViewModel
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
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

/** An activity together with the event it belongs to. */
private data class DashItem(val ui: UiActivity, val eventId: String)

/**
 * Home tab for the organizer side. It lives inside MeeticulousApp's Scaffold, so the top bar and
 * bottom tabs come from there (no sign-out or system padding here).
 *
 * Shows how many events the organizer handles, what is happening right now across those events,
 * and the nearest upcoming event with its upcoming program. Tapping a card opens that event.
 */
@Suppress("UNUSED_PARAMETER") // onCreate / onAnnounce are kept so existing callers still compile
@Composable
fun OrganizerDashboardScreen(
    owned: List<EventInfo>,
    collaborated: List<EventInfo> = emptyList(),
    onCreate: () -> Unit,
    onAnnounce: () -> Unit,
    onOpenEvent: (String) -> Unit,
    vm: OrganizerProgramViewModel = viewModel(),
    profileVm: ProfileViewModel = viewModel()
) {
    val handledEvents = remember(owned, collaborated) { (owned + collaborated).distinctBy { it.id } }
    val ownedIds = remember(handledEvents) { handledEvents.map { it.id } }
    LaunchedEffect(ownedIds) { vm.attach(ownedIds) }

    val raw by vm.activities.collectAsState()
    val error by vm.error.collectAsState()
    val profile by profileVm.profile.collectAsState()
    val username = profile.username.trim().takeIf { it.isNotEmpty() }

    // Re-evaluate "happening now" and "upcoming" twice a minute.
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000.milliseconds)
            value = System.currentTimeMillis()
        }
    }

    val names = remember(handledEvents) { handledEvents.associate { it.id to it.name.ifBlank { "Untitled event" } } }
    val items = remember(raw) {
        raw.map { (docId, a) -> DashItem(toUiActivity("${a.eventId}/$docId", a), a.eventId) }
    }

    // Happening now: started and not yet over, across all of the organizer's events.
    val ongoing = remember(items, now) {
        items.filter {
            val start = it.ui.startMillis
            val end = it.ui.effectiveEnd ?: it.ui.endMillis ?: start
            start != null && end != null && start <= now && now < end
        }.sortedBy { it.ui.startMillis }
    }

    // Nearest event: the soonest one dated today or later; if none, the one with the soonest upcoming activity.
    val nearest = remember(handledEvents, items, now) {
        val zone = ZoneId.systemDefault()
        val todayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        handledEvents.filter { (it.date?.toDate()?.time ?: -1L) >= todayStart }
            .minByOrNull { it.date!!.toDate().time }
            ?: items.filter { (it.ui.startMillis ?: 0L) > now }
                .minByOrNull { it.ui.startMillis ?: Long.MAX_VALUE }
                ?.let { first -> handledEvents.firstOrNull { it.id == first.eventId } }
    }
    // Upcoming program of that nearest event only.
    val upcoming = remember(items, nearest, now) {
        if (nearest == null) emptyList()
        else items.filter { it.eventId == nearest.id && (it.ui.startMillis ?: 0L) > now }
            .sortedBy { it.ui.startMillis }
    }

    val dayFormat = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Cream)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(Modifier.padding(horizontal = 4.dp)) {
            Text(
                if (username != null) "Hello, $username!" else "Hello, organizer!",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Title
            )
            Text(
                "Manage your events and keep attendees updated.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSoft
            )
        }

        error?.let { NoticeBanner(it, Rose, icon = Icons.Default.Warning) }

        EventsHandledCard(count = handledEvents.size)

        // ── Happening now ───────────────────────────────────────────────────
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Happening now", ongoing.size)
            if (ongoing.isEmpty()) {
                EmptyNote("Nothing is happening right now.")
            } else {
                ongoing.forEach { item ->
                    ActivityCard(
                        item = item,
                        live = true,
                        eventName = names[item.eventId],
                        whenText = rangeText(item.ui, dayFormat, timeFormat, withDay = false),
                        onClick = { onOpenEvent(item.eventId) }
                    )
                }
            }
        }

        // ── Up next: the nearest event, then its program as a timeline ──────
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Up next", null)
            if (nearest == null) {
                EmptyNote(if (handledEvents.isEmpty()) "You haven't created or joined any events yet." else "No upcoming events.")
            } else {
                NearestEventCard(nearest, dayFormat) { onOpenEvent(nearest.id) }
                if (upcoming.isEmpty()) {
                    EmptyNote("No more activities scheduled for this event.")
                } else {
                    val shown = upcoming.take(5)
                    Column(Modifier.padding(top = 4.dp)) {
                        shown.forEachIndexed { i, item ->
                            TimelineRow(isFirst = i == 0, isLast = i == shown.lastIndex && upcoming.size <= 5) {
                                ActivityCard(
                                    item = item,
                                    live = false,
                                    eventName = null, // all of these belong to the event shown above
                                    whenText = rangeText(item.ui, dayFormat, timeFormat, withDay = true),
                                    onClick = { onOpenEvent(item.eventId) }
                                )
                            }
                        }
                        if (upcoming.size > 5) {
                            TimelineRow(isFirst = false, isLast = true) {
                                Text(
                                    "and ${upcoming.size - 5} more",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSoft,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Section title with an optional count and a dashed rule, like the day tags on the Program tab. */
@Composable
private fun SectionHeader(title: String, count: Int?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Title)
        if (count != null && count > 0) Pill("$count")
        val rule = Title.copy(alpha = 0.35f)
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .drawBehind {
                    drawLine(
                        color = rule,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, 0f),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                }
        )
    }
}

@Composable
private fun EmptyNote(text: String) {
    val shape = RoundedCornerShape(14.dp)
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = InkSoft,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardFill.copy(alpha = 0.6f))
            .border(1.dp, Title.copy(alpha = 0.15f), shape)
            .padding(14.dp)
    )
}

/** One stop on the vertical timeline: a dot on a line on the left, [content] on the right. */
@Composable
private fun TimelineRow(isFirst: Boolean, isLast: Boolean, content: @Composable () -> Unit) {
    val line = Title.copy(alpha = 0.35f)
    val dot = Rose.deep
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .width(22.dp)
                .fillMaxHeight()
                .drawBehind {
                    val x = 8.dp.toPx()
                    val y = 22.dp.toPx()
                    if (!isFirst) drawLine(line, Offset(x, 0f), Offset(x, y), strokeWidth = 2.dp.toPx())
                    if (!isLast) drawLine(line, Offset(x, y), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                    drawCircle(dot, radius = 5.dp.toPx(), center = Offset(x, y))
                }
        )
        Box(Modifier.weight(1f).padding(bottom = 10.dp)) { content() }
    }
}

/** Big number: how many events this organizer handles. */
@Composable
private fun EventsHandledCard(count: Int) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Rose.cardBrush)
            .border(1.dp, Rose.deep.copy(alpha = 0.6f), shape)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "$count",
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Title
        )
        Text(
            if (count == 1) "event handled" else "events handled",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Ink
        )
    }
}

/** The nearest upcoming event: name, date, venue and how soon it is. */
@Composable
private fun NearestEventCard(event: EventInfo, dayFormat: SimpleDateFormat, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val date = event.date?.toDate()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardFill)
            .border(1.dp, Title.copy(alpha = 0.25f), shape)
            .clickable(onClickLabel = "Open event", onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (date != null) Pill(soonLabel(date))
        Text(
            event.name.ifBlank { "Untitled event" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Title
        )
        if (date != null) Text(dayFormat.format(date), style = MaterialTheme.typography.bodySmall, color = InkSoft)
        if (event.venue.isNotBlank()) Text(event.venue, style = MaterialTheme.typography.bodySmall, color = InkSoft)
    }
}

@Composable
private fun ActivityCard(item: DashItem, live: Boolean, eventName: String?, whenText: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardFill)
            .border(1.dp, if (live) JournalPalette.Accent else Title.copy(alpha = 0.25f), shape)
            .clickable(onClickLabel = "Open event", onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                item.ui.title.ifBlank { "Untitled activity" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (live) {
                Text(
                    "Live",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(JournalPalette.Accent)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
        Text(whenText, style = MaterialTheme.typography.bodySmall, color = InkSoft)
        if (item.ui.venue.isNotBlank()) {
            Text(item.ui.venue, style = MaterialTheme.typography.bodySmall, color = InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (eventName != null) Pill(eventName)
    }
}

@Composable
private fun Pill(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = Ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(CircleShape)
            .background(Rose.fill)
            .border(1.dp, Rose.deep.copy(alpha = 0.6f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

private fun rangeText(a: UiActivity, dayFormat: SimpleDateFormat, timeFormat: SimpleDateFormat, withDay: Boolean): String {
    val start = a.startMillis?.let { Date(it) } ?: return "Time to be announced"
    val end = a.endMillis?.let { Date(it) }
    val time = timeFormat.format(start) + (end?.let { " – ${timeFormat.format(it)}" } ?: "")
    return if (withDay) "${dayFormat.format(start)} · $time" else time
}

private fun soonLabel(date: Date): String {
    val zone = ZoneId.systemDefault()
    val days = ChronoUnit.DAYS.between(LocalDate.now(zone), date.toInstant().atZone(zone).toLocalDate())
    return when {
        days < 0L -> "Underway"
        days == 0L -> "Today"
        days == 1L -> "Tomorrow"
        else -> "In $days days"
    }
}