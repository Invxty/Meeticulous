package com.example.meeticulous.ui.organizer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.data.EventInfo
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.VanillaCream
import com.example.meeticulous.ui.user.AnnouncementVisualTransformation
import com.example.meeticulous.ui.user.EditState
import com.example.meeticulous.ui.user.JournalMessage
import com.example.meeticulous.ui.user.ListKind
import com.example.meeticulous.ui.user.NoticeBanner
import com.example.meeticulous.ui.user.FilterStrip
import com.example.meeticulous.ui.user.LongSetSaver
import com.example.meeticulous.ui.user.ProgramStatus
import com.example.meeticulous.ui.user.StatusSetSaver
import com.example.meeticulous.ui.user.dayStartOf
import com.example.meeticulous.ui.user.announcementTitle
import com.example.meeticulous.ui.user.continueList
import com.example.meeticulous.ui.user.cycleList
import com.example.meeticulous.ui.user.enterInList
import com.example.meeticulous.ui.user.formatAnnouncement
import com.example.meeticulous.ui.user.listKindAt
import com.example.meeticulous.ui.user.toggleBold
import com.example.meeticulous.viewmodel.OrganizerAnnouncementViewModel
import com.example.meeticulous.viewmodel.OrganizerAnnouncementViewModel.Companion.MAX_MESSAGE
import com.example.meeticulous.viewmodel.SentAnnouncement
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.launch

private val Ink = JournalPalette.Ink
private val InkSoft = JournalPalette.InkSoft
private val Title = JournalPalette.Title
private val Cream = JournalPalette.Cream
private val CardFill = JournalPalette.Card
private val Rose = JournalPalette.Rose

private val AnnouncementStringSetSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })

/**
 * Organizer version of the bell screen.
 * Top: a "Create an announcement" card, then the announcements already sent for your events
 * (newest first). Once the card scrolls out of view it becomes a plus button at the lower right.
 * Creating opens a sheet with: Event* , Program (optional activity of that event), Message*.
 * The message supports bold, bullets and numbering (toolbar above the field); it is stored as plain
 * text with **bold** markers and "• " / "1. " line starts, and shown with [formatAnnouncement].
 * A posted announcement appears in the alerts of everyone who joined the event.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizerAnnouncementsScreen(
    owned: List<EventInfo>,
    vm: OrganizerAnnouncementViewModel = viewModel()
) {
    var eventId by rememberSaveable { mutableStateOf<String?>(null) }
    var activityId by rememberSaveable { mutableStateOf<String?>(null) }
    // The message field keeps its selection so the toolbar can format the selected text.
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    val message = field.text
    var composing by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var eventFilter by rememberSaveable(stateSaver = AnnouncementStringSetSaver) { mutableStateOf(emptySet()) }
    var dayFilter by rememberSaveable(stateSaver = LongSetSaver) { mutableStateOf(emptySet()) }
    var statusFilter by rememberSaveable(stateSaver = StatusSetSaver) { mutableStateOf(emptySet()) }
    var earliestFirst by rememberSaveable { mutableStateOf(true) }

    val activities by vm.activities.collectAsState()
    val busy by vm.busy.collectAsState()
    val sent by vm.sent.collectAsState()
    val sentError by vm.sentError.collectAsState()

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun say(text: String) { scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(text) } }
    fun setField(v: TextFieldValue) {
        field = if (v.text.length <= MAX_MESSAGE) v else {
            val cut = v.text.take(MAX_MESSAGE)
            v.copy(text = cut, selection = TextRange(minOf(v.selection.start, cut.length), minOf(v.selection.end, cut.length)))
        }
    }
    fun applyFormat(op: (EditState) -> EditState) {
        val r = op(EditState(field.text, field.selection.start, field.selection.end))
        setField(TextFieldValue(r.text, TextRange(r.start, r.end)))
    }
    val listKind = listKindAt(EditState(field.text, field.selection.start, field.selection.end))
    val messageStyle = remember { AnnouncementVisualTransformation(InkSoft.copy(alpha = 0.55f)) }

    val ownedIds = remember(owned) { owned.map { it.id } }
    LaunchedEffect(ownedIds) { vm.attachSent(ownedIds) }
    // Forget a choice that no longer exists (event removed, activity deleted).
    LaunchedEffect(owned) { if (eventId != null && owned.none { it.id == eventId }) eventId = null }
    LaunchedEffect(eventId) { vm.attach(eventId) }
    // Drop selections of announcements that no longer exist (e.g. just deleted).
    LaunchedEffect(sent) {
        val ids = sent.map { it.announcement.id }.toSet()
        selectedIds = selectedIds.filter { it in ids }.toSet()
        if (sent.isEmpty()) selecting = false
    }
    LaunchedEffect(activities) { if (activityId != null && activities.none { it.id == activityId }) activityId = null }

    val event = owned.firstOrNull { it.id == eventId }
    val activity = activities.firstOrNull { it.id == activityId }
    val eventName = event?.name?.ifBlank { "Untitled event" }
    val timeFormat = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
    val postedFormat = remember { SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()) }
    val chipDayFormat = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val eventOptions = remember(owned) {
        owned.sortedBy { it.date?.toDate()?.time ?: Long.MAX_VALUE }
            .map { it.id to it.name.ifBlank { "Untitled event" } }
    }
    LaunchedEffect(ownedIds) { eventFilter = eventFilter.filter { it in ownedIds }.toSet() }
    val days = remember(sent) {
        sent.mapNotNull { it.announcement.timestamp?.toDate()?.time?.let(::dayStartOf) }.distinct().sorted()
    }
    LaunchedEffect(days) { dayFilter = dayFilter.filter { it in days }.toSet() }
    val today = dayStartOf(System.currentTimeMillis())
    val eventStatuses = remember(owned, today) {
        owned.associate { event ->
            val eventDay = event.date?.toDate()?.time?.let(::dayStartOf)
            event.id to when {
                eventDay == null || eventDay > today -> ProgramStatus.UPCOMING
                eventDay == today -> ProgramStatus.ONGOING
                else -> ProgramStatus.COMPLETED
            }
        }
    }
    val visibleSent = remember(sent, eventFilter, dayFilter, statusFilter, eventStatuses, earliestFirst) {
        val filtered = sent.filter { item ->
            (eventFilter.isEmpty() || item.eventId in eventFilter) &&
                (dayFilter.isEmpty() || item.announcement.timestamp?.toDate()?.time?.let(::dayStartOf) in dayFilter) &&
                (statusFilter.isEmpty() || eventStatuses[item.eventId] in statusFilter)
        }
        val byTime = compareBy<SentAnnouncement> { it.announcement.timestamp?.toDate()?.time ?: Long.MAX_VALUE }
        if (earliestFirst) filtered.sortedWith(byTime) else filtered.sortedWith(byTime.reversed())
    }
    LaunchedEffect(visibleSent) {
        val visibleIds = visibleSent.map { it.announcement.id }.toSet()
        selectedIds = selectedIds.intersect(visibleIds)
    }
    val canPost = event != null && message.replace("*", "").isNotBlank() && !busy

    val listState = rememberLazyListState()
    // The create card is item 0; once it has scrolled away the plus button takes over.
    val showFab by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }

    Box(Modifier.fillMaxSize().background(Cream)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Announcements",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Title
                        )
                        Text("Alerts you send to everyone who joined an event.", color = InkSoft)
                    }
                    CreateCard(enabled = owned.isNotEmpty(), onClick = { composing = true })
                    if (owned.isEmpty()) {
                        Text("Create an event first, then you can announce to its attendees.", color = Ink)
                    }
                }
            }

            sentError?.let { msg -> item(key = "error") { NoticeBanner(msg, Rose, icon = Icons.Default.Warning) } }

            if (owned.isNotEmpty()) {
                if (sent.isEmpty() && sentError == null) {
                    item(key = "empty") {
                        JournalMessage(
                            mark = "🔔",
                            title = "Nothing sent yet",
                            body = "Announcements you post will be listed here."
                        )
                    }
                } else if (sent.isNotEmpty()) {
                    item(key = "sent-title") {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (selecting) {
                                val allSelected = selectedIds.size == sent.size
                                Text(
                                    if (selectedIds.isEmpty()) "Select announcements" else "${selectedIds.size} selected",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Title,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { selectedIds = if (allSelected) emptySet() else sent.map { it.announcement.id }.toSet() }) {
                                    Text(if (allSelected) "Clear" else "Select all", color = Title, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = { selecting = false; selectedIds = emptySet() }) {
                                    Text("Done", color = Ink, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text(
                                    "Sent · ${sent.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = InkSoft,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { selecting = true }) {
                                    Text("Select", color = Title, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            if (sent.isNotEmpty()) {
                item(key = "filters") {
                    AnnouncementFilterBar(
                        eventOptions = eventOptions,
                        selectedEvents = eventFilter,
                        onToggleEvent = { id -> eventFilter = if (id in eventFilter) eventFilter - id else eventFilter + id },
                        onAllEvents = { eventFilter = emptySet() },
                        days = days,
                        selectedDays = dayFilter,
                        onDays = { dayFilter = it },
                        statuses = statusFilter,
                        onStatuses = { statusFilter = it },
                        dayFormat = chipDayFormat,
                        visibleCount = visibleSent.size,
                        earliestFirst = earliestFirst,
                        onSortChange = { earliestFirst = it }
                    )
                }
                if (visibleSent.isEmpty()) {
                    item(key = "no-filter-results") {
                        JournalMessage(
                            mark = "🔍",
                            title = "Nothing matches these filters",
                            body = "Try a different event or date.",
                            actionLabel = "Clear filters",
                            onAction = {
                                eventFilter = emptySet()
                                dayFilter = emptySet()
                                statusFilter = emptySet()
                            }
                        )
                    }
                }
            }

            items(visibleSent, key = { it.announcement.id }) { s ->
                val a = s.announcement
                val checked = a.id in selectedIds
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selecting) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { selectedIds = if (it) selectedIds + a.id else selectedIds - a.id },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Title,
                                uncheckedColor = Title.copy(alpha = 0.6f),
                                checkmarkColor = Cream
                            )
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        SentCard(
                            title = a.title.ifBlank { "Announcement" },
                            message = a.message,
                            time = a.timestamp?.toDate()?.let { postedFormat.format(it) } ?: "Sending…",
                            expanded = !selecting && expandedId == a.id,
                            onToggle = {
                                if (selecting) selectedIds = if (checked) selectedIds - a.id else selectedIds + a.id
                                else expandedId = if (expandedId == a.id) null else a.id
                            }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showFab && owned.isNotEmpty() && !selecting,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            val fabShape = RoundedCornerShape(18.dp)
            FloatingActionButton(
                onClick = { composing = true },
                shape = fabShape,
                containerColor = Rose.mid,
                contentColor = Ink,
                modifier = Modifier.border(1.5.dp, Rose.deep, fabShape)
            ) { Icon(Icons.Default.Add, contentDescription = "Create an announcement") }
        }
        if (selecting && selectedIds.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = { confirmingDelete = true },
                icon = { Icon(Icons.Default.Delete, contentDescription = null) },
                text = { Text("Delete (${selectedIds.size})", fontWeight = FontWeight.Bold) },
                shape = RoundedCornerShape(18.dp),
                containerColor = JournalPalette.Accent,
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    // ── Composer ─────────────────────────────────────────────────────────────
    if (composing) {
        ModalBottomSheet(
            onDismissRequest = { if (!busy) composing = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Cream
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "New announcement",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Title
                )

                PickerField(
                    label = "Event",
                    required = true,
                    value = eventName,
                    placeholder = "Choose an event",
                    enabled = true
                ) { close ->
                    owned.forEach { e ->
                        DropdownMenuItem(
                            text = { Text(e.name.ifBlank { "Untitled event" }, color = Ink) },
                            onClick = {
                                if (eventId != e.id) activityId = null
                                eventId = e.id
                                close()
                            }
                        )
                    }
                }

                PickerField(
                    label = "Program",
                    required = false,
                    value = activity?.let { it.title.ifBlank { "Untitled activity" } },
                    placeholder = when {
                        event == null -> "Choose an event first"
                        activities.isEmpty() -> "This event has no activities yet"
                        else -> "None (whole event)"
                    },
                    enabled = event != null && activities.isNotEmpty()
                ) { close ->
                    DropdownMenuItem(
                        text = { Text("None (whole event)", color = InkSoft) },
                        onClick = { activityId = null; close() }
                    )
                    activities.forEach { a ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(a.title.ifBlank { "Untitled activity" }, color = Ink, fontWeight = FontWeight.Bold)
                                    a.startTime?.toDate()?.let {
                                        Text(timeFormat.format(it), style = MaterialTheme.typography.bodySmall, color = InkSoft)
                                    }
                                }
                            },
                            onClick = { activityId = a.id; close() }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Message *",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Title,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FormatButton(description = "Bold", onClick = { applyFormat(::toggleBold) }) {
                                Text("B", color = Title, fontWeight = FontWeight.Black)
                            }
                            FormatButton(
                                description = when (listKind) {
                                    ListKind.BULLET -> "Bulleted list, tap for numbered"
                                    ListKind.NUMBERED -> "Numbered list, tap to remove"
                                    ListKind.NONE -> "Bulleted list"
                                },
                                active = listKind != ListKind.NONE,
                                onClick = { applyFormat(::cycleList) }
                            ) { ListIcon(numbered = listKind == ListKind.NUMBERED, tint = Ink) }
                        }
                    }
                    OutlinedTextField(
                        value = field,
                        onValueChange = { new ->
                            // Enter at the end of a list line continues the list.
                            val continued = if (new.selection.collapsed)
                                continueList(field.text, EditState(new.text, new.selection.start)) else null
                            setField(continued?.let { TextFieldValue(it.text, TextRange(it.start, it.end)) } ?: new)
                        },
                        visualTransformation = messageStyle,
                        placeholder = { Text("What should attendees know?") },
                        minLines = 4,
                        maxLines = 8,
                        supportingText = { Text("${message.length}/$MAX_MESSAGE", color = InkSoft) },
                        colors = fieldColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            // Keyboards that send Enter as a key press: continue the list here.
                            .onPreviewKeyEvent { e ->
                                val isEnter = e.key == Key.Enter || e.key == Key.NumPadEnter
                                if (isEnter && e.type == KeyEventType.KeyDown && field.selection.collapsed) {
                                    val r = enterInList(EditState(field.text, field.selection.start))
                                    if (r != null) {
                                        setField(TextFieldValue(r.text, TextRange(r.start, r.end)))
                                        true
                                    } else false
                                } else false
                            }
                    )
                }

                Button(
                    onClick = { confirming = true },
                    enabled = canPost,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Title,
                        contentColor = VanillaCream,
                        disabledContainerColor = Title.copy(alpha = 0.35f),
                        disabledContentColor = VanillaCream
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = VanillaCream)
                    else Text("Post announcement", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (confirming && event != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirming = false },
            containerColor = Cream,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Send this announcement?", color = Title, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        announcementTitle(OrganizerAnnouncementViewModel.titleFor(eventName.orEmpty(), activity)),
                        fontWeight = FontWeight.ExtraBold,
                        color = Title
                    )
                    Text(formatAnnouncement(message.trim()), color = Ink)
                    Text("Everyone who joined this event will get it in their alerts.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.post(event.id, eventName.orEmpty(), activity, message) { err ->
                            confirming = false
                            if (err == null) {
                                field = TextFieldValue("")
                                activityId = null
                                composing = false
                                say("Announcement sent")
                            } else say(err)
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = Title, contentColor = VanillaCream)
                ) { Text(if (busy) "Sending…" else "Send", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirming = false }, enabled = !busy) { Text("Cancel", color = InkSoft) } }
        )
    }

    if (confirmingDelete) {
        val doomed = sent.filter { it.announcement.id in selectedIds }
        AlertDialog(
            onDismissRequest = { if (!busy) confirmingDelete = false },
            containerColor = Cream,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    if (doomed.size == 1) "Delete 1 announcement?" else "Delete ${doomed.size} announcements?",
                    color = Title,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    doomed.take(5).forEach {
                        Text("• ${it.announcement.title.ifBlank { "Announcement" }}", color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (doomed.size > 5) Text("and ${doomed.size - 5} more", color = InkSoft)
                    Text(
                        "They will disappear from attendees' alerts too. This can't be undone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.deleteSent(doomed.map { it.announcement.id }) { err ->
                            confirmingDelete = false
                            if (err == null) {
                                selecting = false
                                selectedIds = emptySet()
                                say(if (doomed.size == 1) "Announcement deleted" else "${doomed.size} announcements deleted")
                            } else say(err)
                        }
                    },
                    enabled = !busy && doomed.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = JournalPalette.Accent, contentColor = Color.White)
                ) { Text(if (busy) "Deleting…" else "Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = false }, enabled = !busy) { Text("Cancel", color = InkSoft) } }
        )
    }
}

@Composable
private fun AnnouncementFilterBar(
    eventOptions: List<Pair<String, String>>,
    selectedEvents: Set<String>,
    onToggleEvent: (String) -> Unit,
    onAllEvents: () -> Unit,
    days: List<Long>,
    selectedDays: Set<Long>,
    onDays: (Set<Long>) -> Unit,
    statuses: Set<ProgramStatus>,
    onStatuses: (Set<ProgramStatus>) -> Unit,
    dayFormat: SimpleDateFormat,
    visibleCount: Int,
    earliestFirst: Boolean,
    onSortChange: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CompactAnnouncementFilterStrip(
            days = days,
            selectedDays = selectedDays,
            onDays = onDays,
            statuses = statuses,
            onStatuses = onStatuses,
            selectedEvents = selectedEvents,
            onToggleEvent = onToggleEvent,
            onShowAllEvents = onAllEvents,
            dayFormat = dayFormat,
            eventOptions = eventOptions
        )

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (visibleCount == 1) "1 announcement" else "$visibleCount announcements",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = InkSoft,
                maxLines = 1
            )
            Row(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardFill)
                    .border(1.dp, JournalPalette.Plum.deep.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            ) {
                AnnouncementSortSegment("Earliest", earliestFirst) { onSortChange(true) }
                AnnouncementSortSegment("Latest", !earliestFirst) { onSortChange(false) }
            }
        }
    }
}

@Composable
private fun CompactAnnouncementFilterStrip(
    days: List<Long>,
    selectedDays: Set<Long>,
    onDays: (Set<Long>) -> Unit,
    statuses: Set<ProgramStatus>,
    onStatuses: (Set<ProgramStatus>) -> Unit,
    selectedEvents: Set<String>,
    onToggleEvent: (String) -> Unit,
    onShowAllEvents: () -> Unit,
    dayFormat: SimpleDateFormat,
    eventOptions: List<Pair<String, String>>
) {
    val density = LocalDensity.current
    val leftInset = with(density) { 30.dp.roundToPx() }
    val rightInset = with(density) { 15.dp.roundToPx() }
    val stripTopInset = with(density) { 12.dp.roundToPx() }

    Layout(
        content = {
            FilterStrip(
                days = days,
                selectedDays = selectedDays,
                onDays = onDays,
                statuses = statuses,
                onStatuses = onStatuses,
                shownEventIds = selectedEvents,
                onToggleEvent = onToggleEvent,
                onShowAllEvents = onShowAllEvents,
                dayFormat = dayFormat,
                eventOptions = eventOptions
            )
        },
        modifier = Modifier.fillMaxWidth()
    ) { measurables, constraints ->
        val expandedWidth = constraints.maxWidth + leftInset + rightInset
        val strip = measurables.single().measure(Constraints.fixedWidth(expandedWidth))
        val height = (strip.height - stripTopInset).coerceAtLeast(0)

        layout(constraints.maxWidth, height) {
            strip.placeRelative(x = -leftInset, y = -stripTopInset)
        }
    }
}

@Composable
private fun AnnouncementSortSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .background(if (selected) Rose.mid else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            if (label == "Earliest") Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = Ink,
            modifier = Modifier.size(18.dp)
        )
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = Ink,
            maxLines = 1
        )
    }
}

/** The card at the top of the list. */
@Composable
private fun CreateCard(enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape)
            .background(CardFill)
            .border(1.dp, Title.copy(alpha = 0.25f), shape)
            .clickable(enabled = enabled, onClickLabel = "Create an announcement", role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Create an announcement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
            Text("Pick an event and write a message for its attendees.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Rose.mid)
                .border(1.5.dp, Rose.deep, CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Add, contentDescription = null, tint = Ink) }
    }
}

/** One announcement already sent. Tap to read the whole message. */
@Composable
private fun SentCard(title: String, message: String, time: String, expanded: Boolean, onToggle: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardFill)
            .border(1.dp, Title.copy(alpha = 0.25f), shape)
            .clickable(onClickLabel = if (expanded) "Collapse" else "Read all", onClick = onToggle)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            announcementTitle(title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Title,
            maxLines = if (expanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            formatAnnouncement(message),
            style = MaterialTheme.typography.bodyMedium,
            color = Ink,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis
        )
        Text(time, style = MaterialTheme.typography.labelSmall, color = InkSoft)
    }
}

/** Small toolbar button above the message field; [active] fills it in rose. */
@Composable
private fun FormatButton(
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .size(width = 44.dp, height = 40.dp)
            .clip(shape)
            .background(if (active) Rose.mid else CardFill)
            .border(1.dp, if (active) Rose.deep else Title.copy(alpha = 0.35f), shape)
            .semantics { contentDescription = description }
            .clickable(onClickLabel = description, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** The usual list icons: dots with lines for bullets, 1-2-3 with lines for numbers. Drawn here, so no icon library is needed. */
@Composable
private fun ListIcon(numbered: Boolean, tint: Color) {
    val measurer = rememberTextMeasurer()
    val digitStyle = TextStyle(fontSize = 6.5.sp, fontWeight = FontWeight.Bold, color = tint)
    Canvas(Modifier.size(22.dp)) {
        val rowH = size.height / 3f
        repeat(3) { i ->
            val cy = rowH * i + rowH / 2f
            if (numbered) {
                val digit = measurer.measure("${i + 1}", digitStyle)
                drawText(digit, topLeft = Offset(0f, cy - digit.size.height / 2f))
            } else {
                drawCircle(tint, radius = 1.7.dp.toPx(), center = Offset(2.dp.toPx(), cy))
            }
            drawLine(
                tint,
                start = Offset(7.dp.toPx(), cy),
                end = Offset(size.width, cy),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

/** Labeled dropdown field in the journal style; [content] fills the menu and gets a close() callback. */
@Composable
private fun PickerField(
    label: String,
    required: Boolean,
    value: String?,
    placeholder: String,
    enabled: Boolean,
    content: @Composable (close: () -> Unit) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    var width by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    val shape = RoundedCornerShape(12.dp)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            if (required) "$label *" else "$label (optional)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Title
        )
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .alpha(if (enabled) 1f else 0.5f)
                    .clip(shape)
                    .background(CardFill)
                    .border(1.dp, Title.copy(alpha = if (open) 0.9f else 0.35f), shape)
                    .clickable(enabled = enabled, role = Role.Button) { open = true }
                    .onSizeChanged { width = with(density) { it.width.toDp() } }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    value ?: placeholder,
                    color = if (value != null) Ink else InkSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Ink
                )
            }
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                modifier = Modifier.width(width).background(CardFill)
            ) { content { open = false } }
        }
    }
}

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