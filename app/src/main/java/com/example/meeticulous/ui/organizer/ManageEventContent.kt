@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.meeticulous.ui.organizer

import android.content.ClipData
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.data.EventActivity
import com.example.meeticulous.data.EventInfo
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.VanillaCream
import com.example.meeticulous.ui.user.ActivityCard
import com.example.meeticulous.ui.user.CardMode
import com.example.meeticulous.ui.user.DateTag
import com.example.meeticulous.ui.user.JournalMessage
import com.example.meeticulous.ui.user.NO_DATE
import com.example.meeticulous.ui.user.NoticeBanner
import com.example.meeticulous.ui.user.dayStartOf
import com.example.meeticulous.ui.user.toUiActivity
import com.example.meeticulous.ui.user.qrBitmap
import com.example.meeticulous.viewmodel.ActivityDraft
import com.example.meeticulous.viewmodel.AdminCodeViewModel
import com.example.meeticulous.viewmodel.OrganizerEntry
import com.example.meeticulous.viewmodel.OrganizersViewModel
import com.example.meeticulous.viewmodel.EventCodeViewModel
import com.example.meeticulous.viewmodel.EventProgramViewModel
import com.example.meeticulous.viewmodel.ScheduleRules
import com.example.meeticulous.viewmodel.SessionState
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.launch

private val Ink = JournalPalette.Ink
private val InkSoft = JournalPalette.InkSoft
private val Title = JournalPalette.Title
private val Cream = JournalPalette.Cream
private val CardFill = JournalPalette.Card
private val Rose = JournalPalette.Rose
private val Plum = JournalPalette.Plum

private data class EditorState(val existing: EventActivity?)

/**
 * Body of the "Manage event" page (called from OrganizerHomeScreen). Shows the user and admin
 * event codes and the ENTIRE program of the managed event, with add / edit / delete.
 * The event is SessionState.managedEventId, the same value the code cards already follow.
 * The header and back arrow come from the app's top bar, so none are drawn here.
 */
@Composable
fun ManageEventContent(
    vm: EventProgramViewModel = viewModel(),
    userCodeVm: EventCodeViewModel = viewModel(),
    adminCodeVm: AdminCodeViewModel = viewModel(),
    organizersVm: OrganizersViewModel = viewModel()
) {
    val eventId by SessionState.managedEventId.collectAsState()
    val id = eventId
    if (id == null) {
        Box(Modifier.fillMaxSize().background(Cream).padding(20.dp)) {
            JournalMessage(mark = "📓", title = "No event selected", body = "Pick one of your events to manage it.")
        }
    } else {
        ManageEventBody(id, vm, userCodeVm, adminCodeVm, organizersVm)
    }
}

@Composable
private fun ManageEventBody(
    eventId: String,
    vm: EventProgramViewModel,
    userCodeVm: EventCodeViewModel,
    adminCodeVm: AdminCodeViewModel,
    organizersVm: OrganizersViewModel
) {
    LaunchedEffect(eventId) { vm.attach(eventId) }

    val activities by vm.activities.collectAsState()
    val eventDate by vm.eventDate.collectAsState()
    val eventInfo by vm.eventInfo.collectAsState()
    val loadError by vm.error.collectAsState()
    val busy by vm.busy.collectAsState()
    val userCode by userCodeVm.code.collectAsState()
    val userBusy by userCodeVm.busy.collectAsState()
    val userCodeError by userCodeVm.error.collectAsState()
    val adminCode by adminCodeVm.code.collectAsState()
    val adminBusy by adminCodeVm.busy.collectAsState()
    val adminCodeError by adminCodeVm.error.collectAsState()
    val organizers by organizersVm.organizers.collectAsState()
    val isCreator by organizersVm.isCreator.collectAsState()
    val organizersBusy by organizersVm.busy.collectAsState()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val userQrBitmap = remember(userCode) { userCode?.let(::qrBitmap) }
    var showUserQr by remember { mutableStateOf(value = false) }

    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000.milliseconds)
            value = System.currentTimeMillis()
        }
    }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun say(message: String) { scope.launch { snackbar.showSnackbar(message) } }
    fun copyCode(code: String, message: String) {
        scope.launch {
            clipboard.setClipEntry(ClipData.newPlainText("Meeticulous code", code).toClipEntry())
            snackbar.showSnackbar(message)
        }
    }
    val qrSaveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) {
            val saved = userQrBitmap?.let { bitmap ->
                runCatching {
                    val output = context.contentResolver.openOutputStream(uri)
                        ?: error("Unable to open the selected location")
                    output.use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                }.isSuccess
            } == true
            if (saved) showUserQr = false
            say(if (saved) "Event QR saved" else "Could not save the event QR")
        }
    }

    var editor by remember { mutableStateOf<EditorState?>(null) }
    var pendingSave by remember { mutableStateOf<ActivityDraft?>(null) }
    var pendingDelete by remember { mutableStateOf<EventActivity?>(null) }
    var pendingBulkDelete by remember { mutableStateOf(false) }
    var pendingRegen by remember { mutableStateOf<String?>(null) } // "user" or "admin"
    var pendingEventDelete by remember { mutableStateOf(false) }
    var showOrganizers by remember { mutableStateOf(false) }
    var pendingOrganizerRemove by remember { mutableStateOf<OrganizerEntry?>(null) }
    var replaceCodeOnRemove by remember { mutableStateOf(true) }
    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val byId = remember(activities) { activities.associateBy { it.id } }
    val groups = remember(activities) {
        activities.map { toUiActivity(it.id, it) }
            .groupBy { it.startMillis?.let(::dayStartOf) ?: NO_DATE } // already chronological
    }
    val dayFormat = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    // Drop selections of activities that no longer exist (e.g. just deleted).
    LaunchedEffect(activities) {
        selectedIds = selectedIds.filter { it in byId }.toSet()
        if (activities.isEmpty()) selecting = false
    }

    Box(Modifier.fillMaxSize().background(Cream)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "event-details") {
                EventDetailsCard(eventInfo)
            }
            item(key = "codes") {
                EventCodesCard(
                    userCode = userCode,
                    adminCode = adminCode,
                    userBusy = userBusy,
                    adminBusy = adminBusy,
                    showAdminCode = isCreator,
                    errors = listOfNotNull(userCodeError, adminCodeError.takeIf { isCreator }),
                    onCopyUser = { userCode?.let { copyCode(it, "User code copied") } },
                    onShowUserQr = { if (userCode != null) showUserQr = true },
                    onCopyAdmin = { adminCode?.let { copyCode(it, "Admin code copied") } },
                    onNewUser = { if (userCode == null) userCodeVm.generate() else pendingRegen = "user" },
                    onNewAdmin = { if (adminCode == null) adminCodeVm.generate() else pendingRegen = "admin" }
                )
            }
            item(key = "organizers") {
                OrganizersRow(count = organizers.size, onClick = { showOrganizers = true })
            }
            if (isCreator) {
                item(key = "delete-event") {
                    Button(
                        onClick = { pendingEventDelete = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = JournalPalette.Accent, contentColor = Color.White),
                        border = BorderStroke(1.5.dp, JournalPalette.Accent)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Delete event", fontWeight = FontWeight.Bold)
                    }
                }
            }
            item(key = "program-title") {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (selecting) {
                        val allSelected = activities.isNotEmpty() && selectedIds.size == activities.size
                        Text(
                            if (selectedIds.isEmpty()) "Select activities" else "${selectedIds.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Title,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { selectedIds = if (allSelected) emptySet() else activities.map { it.id }.toSet() }) {
                            Text(if (allSelected) "Clear" else "Select all", color = Title, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { selecting = false; selectedIds = emptySet() }) {
                            Text("Done", color = Ink, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(
                            "Program",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Title,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (activities.size == 1) "1 activity" else "${activities.size} activities",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = InkSoft
                        )
                        if (activities.isNotEmpty()) {
                            TextButton(onClick = { selecting = true }) {
                                Text("Select", color = Title, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            loadError?.let { msg -> item(key = "error") { NoticeBanner(msg, Rose, icon = Icons.Default.Warning) } }
            if (activities.isEmpty() && loadError == null) {
                item(key = "empty") {
                    JournalMessage(
                        mark = "🗒️",
                        title = "No activities yet",
                        body = "Tap Add activity to start building this event's program."
                    )
                }
            }
            groups.forEach { (day, list) ->
                item(key = "day-$day") {
                    DateTag(if (day == NO_DATE) "Date to be announced" else dayFormat.format(Date(day)), list.size)
                }
                items(list.size, key = { i -> list[i].id }) { i ->
                    val a = list[i]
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
                            ActivityCard(
                                activity = a,
                                status = a.statusAt(now),
                                mode = CardMode.ADMIN,
                                isAdded = false,
                                conflicts = emptyList(),
                                timeFormat = timeFormat,
                                onClick = {
                                    if (selecting) selectedIds = if (checked) selectedIds - a.id else selectedIds + a.id
                                    else byId[a.id]?.let { editor = EditorState(it) } // tap = edit
                                },
                                onAdd = {},
                                onRemove = {}
                            )
                        }
                    }
                }
            }
        }

        val fabShape = RoundedCornerShape(18.dp)
        if (selecting) {
            if (selectedIds.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { pendingBulkDelete = true },
                    icon = { Icon(Icons.Default.Delete, contentDescription = null) },
                    text = { Text("Delete (${selectedIds.size})", fontWeight = FontWeight.Bold) },
                    shape = fabShape,
                    containerColor = JournalPalette.Accent,
                    contentColor = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
                )
            }
        } else {
            ExtendedFloatingActionButton(
                onClick = { editor = EditorState(null) },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add activity", fontWeight = FontWeight.Bold) },
                shape = fabShape,
                containerColor = Rose.mid,
                contentColor = Ink,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).border(1.5.dp, Rose.deep, fabShape)
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
    }

    // ── Dialogs ──────────────────────────────────────────────────────────────
    val qrCode = userCode
    if (showUserQr && qrCode != null && userQrBitmap != null) {
        AlertDialog(
            onDismissRequest = { showUserQr = false },
            containerColor = CardFill,
            title = { Text("Event join QR", color = Title, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(
                        bitmap = userQrBitmap.asImageBitmap(),
                        contentDescription = "QR code for joining this event",
                        modifier = Modifier.size(240.dp).background(Color.White).padding(8.dp)
                    )
                    Text("Scan this code to join the event.", color = InkSoft)
                    Text(qrCode, color = Title, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    qrSaveLauncher.launch("Meeticulous_event_join_$qrCode.png")
                }) {
                    Text("Download", color = Title, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUserQr = false }) { Text("Close", color = InkSoft) }
            }
        )
    }
    if (pendingEventDelete && isCreator) {
        ConfirmDialog(
            title = "Delete this event?",
            confirmLabel = "Delete event",
            destructive = true,
            busy = busy,
            onConfirm = {
                vm.deleteEvent(eventId) { error ->
                    pendingEventDelete = false
                    if (error == null) {
                        SessionState.manageEvent(null)
                        say("Event deleted")
                    } else say(error)
                }
            },
            onDismiss = { if (!busy) pendingEventDelete = false }
        ) {
            Text(
                "This permanently removes the event, its activities, announcements, codes, and event memberships.",
                color = Ink
            )
            Text("This can't be undone.", color = JournalPalette.Accent, fontWeight = FontWeight.Bold)
        }
    }

    editor?.let { st ->
        ActivityEditorDialog(
            existing = st.existing,
            eventDate = eventDate,
            eventStartMillis = eventInfo?.startTime?.toDate()?.time,
            eventEndMillis = eventInfo?.endTime?.toDate()?.time,
            onDismiss = { if (!busy) editor = null },
            onSave = { draft -> pendingSave = draft },
            onDelete = st.existing?.let { ex -> { pendingDelete = ex } }
        )
    }

    pendingSave?.let { draft ->
        val existing = editor?.existing
        ConfirmDialog(
            title = if (existing == null) "Add this activity?" else "Save your changes?",
            confirmLabel = if (existing == null) "Add" else "Save",
            busy = busy,
            onConfirm = {
                vm.save(eventId, existing, draft) { err ->
                    pendingSave = null
                    if (err == null) {
                        editor = null
                        say(if (existing == null) "Activity added" else "Changes saved")
                    } else say(err)
                }
            },
            onDismiss = { pendingSave = null }
        ) {
            Text(draft.title.trim(), fontWeight = FontWeight.ExtraBold, color = Title)
            Text(scheduleText(draft.startMillis, draft.endMillis), color = Ink)
            if (draft.venue.isNotBlank()) Text("Venue: ${draft.venue.trim()}", color = InkSoft)
            if (draft.speaker.isNotBlank()) Text("Speaker: ${draft.speaker.trim()}", color = InkSoft)
        }
    }

    pendingDelete?.let { act ->
        ConfirmDialog(
            title = "Remove this activity?",
            confirmLabel = "Delete",
            destructive = true,
            busy = busy,
            onConfirm = {
                vm.delete(act) { err ->
                    pendingDelete = null
                    if (err == null) {
                        editor = null
                        say("Activity removed")
                    } else say(err)
                }
            },
            onDismiss = { pendingDelete = null }
        ) {
            Text("\"${act.title}\" will be removed from the program. This can't be undone.", color = Ink)
        }
    }

    if (pendingBulkDelete) {
        val doomed = activities.filter { it.id in selectedIds }
        ConfirmDialog(
            title = if (doomed.size == 1) "Remove 1 activity?" else "Remove ${doomed.size} activities?",
            confirmLabel = "Delete",
            destructive = true,
            busy = busy,
            onConfirm = {
                vm.deleteMany(doomed) { err ->
                    pendingBulkDelete = false
                    if (err == null) {
                        selecting = false
                        selectedIds = emptySet()
                        say(if (doomed.size == 1) "Activity removed" else "${doomed.size} activities removed")
                    } else say(err)
                }
            },
            onDismiss = { pendingBulkDelete = false }
        ) {
            doomed.take(5).forEach { Text("• ${it.title}", color = Ink) }
            if (doomed.size > 5) Text("and ${doomed.size - 5} more", color = InkSoft)
            Text("This can't be undone.", color = InkSoft)
        }
    }

    if (showOrganizers) {
        OrganizersDialog(
            organizers = organizers,
            currentUid = organizersVm.currentUid,
            canRemove = isCreator,
            onRemove = { replaceCodeOnRemove = true; pendingOrganizerRemove = it },
            onDismiss = { showOrganizers = false }
        )
    }

    pendingOrganizerRemove?.let { target ->
        ConfirmDialog(
            title = "Remove ${target.name}?",
            confirmLabel = "Remove",
            destructive = true,
            busy = organizersBusy,
            onConfirm = {
                organizersVm.remove(target.uid) { err ->
                    pendingOrganizerRemove = null
                    if (err == null) {
                        // Replacing the admin code stops the removed person from rejoining with the old one.
                        if (replaceCodeOnRemove && adminCode != null) adminCodeVm.generate()
                        say("${target.name} removed")
                    } else say(err)
                }
            },
            onDismiss = { pendingOrganizerRemove = null }
        ) {
            Text("They lose organizer access to this event.", color = Ink)
            if (adminCode != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = replaceCodeOnRemove,
                            role = Role.Checkbox,
                            onValueChange = { replaceCodeOnRemove = it }
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = replaceCodeOnRemove,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = Title,
                            uncheckedColor = Title.copy(alpha = 0.6f),
                            checkmarkColor = Cream
                        )
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Also replace the admin code so they can't rejoin with it",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink
                    )
                }
            }
        }
    }

    pendingRegen?.let { which ->
        ConfirmDialog(
            title = if (which == "user") "Replace the user code?" else "Replace the admin code?",
            confirmLabel = "Replace",
            onConfirm = {
                if (which == "user") userCodeVm.generate() else adminCodeVm.generate()
                pendingRegen = null
            },
            onDismiss = { pendingRegen = null }
        ) { Text("The current code will stop working for new people. A new one is created right away.", color = Ink) }
    }
}

// ── Organizers ───────────────────────────────────────────────────────────────

@Composable
private fun OrganizersRow(count: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardFill)
            .border(1.dp, Title.copy(alpha = 0.25f), shape)
            .clickable(onClickLabel = "View organizers", role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Person, contentDescription = null, tint = Title, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            "Organizers",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Title,
            modifier = Modifier.weight(1f)
        )
        Text(count.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = InkSoft)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun OrganizersDialog(
    organizers: List<OrganizerEntry>,
    currentUid: String?,
    canRemove: Boolean,
    onRemove: (OrganizerEntry) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardFill,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Organizers", fontWeight = FontWeight.ExtraBold, color = Title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    organizers.forEach { o ->
                        OrganizerRow(
                            entry = o,
                            isMe = o.uid == currentUid,
                            showRemove = canRemove && !o.isCreator,
                            onRemove = { onRemove(o) }
                        )
                    }
                }
                Text(
                    if (canRemove) "Share the admin code to add more organizers."
                    else "Only the event creator can remove organizers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSoft
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = Ink, fontWeight = FontWeight.Bold) }
        }
    )
}

@Composable
private fun OrganizerRow(entry: OrganizerEntry, isMe: Boolean, showRemove: Boolean, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Rose.fill)
                .border(1.dp, Rose.deep.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                entry.name.trim().firstOrNull()?.uppercase() ?: "?",
                fontWeight = FontWeight.ExtraBold,
                color = Title
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                (if (entry.isCreator) "Creator" else "Organizer") + if (isMe) " · You" else "",
                style = MaterialTheme.typography.labelMedium,
                color = InkSoft
            )
        }
        if (showRemove) {
            Spacer(Modifier.width(8.dp))
            SmallPill("Remove", filled = false, onClick = onRemove)
        }
    }
}

// ── Event details card ───────────────────────────────────────────────────────

@Composable
private fun EventDetailsCard(eventInfo: EventInfo?) {
    var expanded by remember(eventInfo?.id) { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardFill)
            .border(1.dp, Title.copy(alpha = 0.25f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Event details",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Title,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse event details" else "Expand event details",
                tint = Title
            )
        }
        if (expanded) {
            eventInfo?.let { event ->
                Text(
                    event.name.ifBlank { "Untitled event" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )
                val dateText = event.date?.toDate()?.let(dateFormat::format)
                val timeText = listOfNotNull(
                    event.startTime?.toDate()?.let(timeFormat::format),
                    event.endTime?.toDate()?.let(timeFormat::format)
                ).joinToString(" – ")
                val details = listOfNotNull(dateText, timeText.takeIf { it.isNotBlank() }).joinToString(" · ")
                if (details.isNotBlank()) Text(details, style = MaterialTheme.typography.bodySmall, color = InkSoft)
            }
        }
    }
}

// ── Compact codes card ───────────────────────────────────────────────────────

@Composable
private fun EventCodesCard(
    userCode: String?,
    adminCode: String?,
    userBusy: Boolean,
    adminBusy: Boolean,
    showAdminCode: Boolean,
    errors: List<String>,
    onCopyUser: () -> Unit,
    onShowUserQr: () -> Unit,
    onCopyAdmin: () -> Unit,
    onNewUser: () -> Unit,
    onNewAdmin: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardFill)
            .border(1.dp, Title.copy(alpha = 0.25f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Event codes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Title,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse event codes" else "Expand event codes",
                tint = Title
            )
        }
        if (expanded) {
            CodeLine("User event code", userCode, userBusy, onCopyUser, onNewUser, onShowUserQr)
            if (showAdminCode) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Title.copy(alpha = 0.15f)))
                CodeLine("Admin event code", adminCode, adminBusy, onCopyAdmin, onNewAdmin)
            }
            errors.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = JournalPalette.Accent)
            }
            Text(
                "A new code stops the old one from working for new people.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft
            )
        }
    }
}

@Composable
private fun CodeLine(
    label: String,
    code: String?,
    busy: Boolean,
    onCopy: () -> Unit,
    onNew: () -> Unit,
    onShowQr: (() -> Unit)? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = InkSoft)
                if (code != null && onShowQr != null) {
                    IconButton(onClick = onShowQr, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.QrCode2, contentDescription = "Show event join QR", tint = Title, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Text(
                code ?: "No code yet",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (code != null) 3.sp else 0.sp,
                color = if (code != null) Title else InkSoft
            )
        }
        if (code != null) SmallPill("Copy", filled = false, onClick = onCopy)
        SmallPill(if (code == null) "Generate" else "New code", filled = true, enabled = !busy, onClick = onNew)
    }
}

@Composable
private fun SmallPill(label: String, filled: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .height(34.dp)
            .clip(shape)
            .background(if (filled) Title.copy(alpha = if (enabled) 1f else 0.35f) else Color.Transparent)
            .border(1.dp, Title, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (filled) VanillaCream else Title,
            maxLines = 1
        )
    }
}

// ── Editor ───────────────────────────────────────────────────────────────────

@Composable
private fun ActivityEditorDialog(
    existing: EventActivity?,
    eventDate: LocalDate?,
    eventStartMillis: Long?,
    eventEndMillis: Long?,
    onDismiss: () -> Unit,
    onSave: (ActivityDraft) -> Unit,
    onDelete: (() -> Unit)?
) {
    val zone = remember { ZoneId.systemDefault() }
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var venue by remember { mutableStateOf(existing?.venue.orEmpty()) }
    var speaker by remember { mutableStateOf(existing?.speaker.orEmpty()) }
    val defaultStart = eventDate?.atTime(9, 0)?.atZone(zone)?.toInstant()?.toEpochMilli()
    val defaultEnd = eventDate?.atTime(10, 0)?.atZone(zone)?.toInstant()?.toEpochMilli()
    var start by remember(existing, eventDate) { mutableStateOf(existing?.startTime?.toDate()?.time ?: defaultStart) }
    var end by remember(existing, eventDate) { mutableStateOf(existing?.endTime?.toDate()?.time ?: defaultEnd) }
    var showTimePicker by remember { mutableStateOf(false) }
    var triedSave by remember { mutableStateOf(false) }

    val original = remember(existing) { existing?.let { it.startTime?.toDate()?.time to it.endTime?.toDate()?.time } }
    val isPast = (original?.first ?: Long.MAX_VALUE) < System.currentTimeMillis()
    val scheduleError = ScheduleRules.validate(
        start,
        end,
        original,
        eventDate = eventDate,
        eventStartMillis = eventStartMillis,
        eventEndMillis = eventEndMillis
    )
    val showScheduleError = scheduleError != null && ((start != null && end != null) || triedSave)

    // Anything different from what the editor opened with counts as an unsaved change.
    val dirty = title != existing?.title.orEmpty() ||
            description != existing?.description.orEmpty() ||
            venue != existing?.venue.orEmpty() ||
            speaker != existing?.speaker.orEmpty() ||
            start != existing?.startTime?.toDate()?.time ||
            end != existing?.endTime?.toDate()?.time
    var confirmDiscard by remember { mutableStateOf(false) }
    // Back, tapping outside and Cancel all ask first when something would be lost.
    val tryClose: () -> Unit = {
        if (dirty) {
            confirmDiscard = true
        } else {
            onDismiss()
        }
    }

    fun timeOf(ms: Long?): LocalTime? = ms?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime().withSecond(0).withNano(0) }
    fun millis(d: LocalDate, t: LocalTime): Long = d.atTime(t).atZone(zone).toInstant().toEpochMilli()
    val hour = 3_600_000L
    val today = LocalDate.now(zone)
    val timeText = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

    AlertDialog(
        onDismissRequest = tryClose,
        containerColor = CardFill,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                if (existing == null) "New activity" else "Edit activity",
                fontWeight = FontWeight.ExtraBold,
                color = Title
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    isError = triedSave && title.isBlank(),
                    supportingText = if (triedSave && title.isBlank()) { { Text("Add a title for this activity.") } } else null,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    minLines = 2,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = venue,
                    onValueChange = { venue = it },
                    label = { Text("Venue") },
                    singleLine = true,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = speaker,
                    onValueChange = { speaker = it },
                    label = { Text("Speaker") },
                    singleLine = true,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Time", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Title)
                PickerChip(
                    text = if (start != null && end != null) "${timeOf(start)?.format(timeText)} – ${timeOf(end)?.format(timeText)}" else "Set start and end time",
                    modifier = Modifier.fillMaxWidth()
                ) { showTimePicker = true }
                if (isPast && existing != null) {
                    Text(
                        "This activity is already in the past, so it can't be moved to another past date.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft
                    )
                }
                if (showScheduleError) {
                    Text(scheduleError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = JournalPalette.Accent)
                }
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete this activity", color = JournalPalette.Accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    triedSave = true
                    if (title.isNotBlank() && scheduleError == null) {
                        onSave(ActivityDraft(title, description, venue, speaker, start, end))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Rose.mid, contentColor = Ink),
                border = BorderStroke(1.5.dp, Rose.deep)
            ) { Text("Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = tryClose) { Text("Cancel", color = Ink) } }
    )

    if (confirmDiscard) {
        ConfirmDialog(
            title = "Discard your changes?",
            confirmLabel = "Discard",
            destructive = true,
            dismissLabel = "Keep editing",
            onConfirm = { confirmDiscard = false; onDismiss() },
            onDismiss = { confirmDiscard = false }
        ) {
            Text(
                if (existing == null) "This activity hasn't been added yet. Closing now will lose what you entered."
                else "You have edits that haven't been saved. Closing now will lose them.",
                color = Ink
            )
        }
    }

    if (showTimePicker) {
        TimeRangePickDialog(
            initialStart = timeOf(start) ?: LocalTime.of(9, 0),
            initialEnd = timeOf(end) ?: timeOf(start)?.plusHours(1) ?: LocalTime.of(10, 0),
            onConfirm = { st, en ->
                start = millis(eventDate ?: today, st)
                end = millis(eventDate ?: today, en)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Ink,
    unfocusedTextColor = Ink,
    focusedBorderColor = Plum.deep,
    unfocusedBorderColor = Plum.deep.copy(alpha = 0.45f),
    focusedLabelColor = Title,
    unfocusedLabelColor = InkSoft,
    cursorColor = Ink
)

@Composable
private fun PickerChip(text: String, modifier: Modifier, onClick: (() -> Unit)?) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .height(44.dp)
            .clip(shape)
            .background(Cream)
            .border(1.dp, Plum.deep.copy(alpha = 0.45f), shape)
            .clickable(enabled = onClick != null, role = Role.Button) { onClick?.invoke() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = Ink, maxLines = 1) }
}

/** One dialog for the whole time range: set the start, tap Next, set the end, tap Done. */
@Composable
private fun TimeRangePickDialog(
    initialStart: LocalTime,
    initialEnd: LocalTime,
    onConfirm: (LocalTime, LocalTime) -> Unit,
    onDismiss: () -> Unit
) {
    val timeText = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    var step by remember { mutableStateOf(0) } // 0 = start, 1 = end
    var startTime by remember { mutableStateOf(initialStart) }
    var endTime by remember { mutableStateOf(initialEnd) }

    // Moving to the end step: if the end isn't after the start, suggest an hour later.
    fun goToEnd() {
        if (!endTime.isAfter(startTime)) {
            endTime = if (startTime.hour >= 23) LocalTime.of(23, 59) else startTime.plusHours(1)
        }
        step = 1
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = CardFill, border = BorderStroke(1.dp, Title.copy(alpha = 0.25f))) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Set time", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Title)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeStepChip("Starts", startTime.format(timeText), step == 0, Modifier.weight(1f)) { step = 0 }
                    TimeStepChip("Ends", endTime.format(timeText), step == 1, Modifier.weight(1f)) { if (step == 0) goToEnd() }
                }
                // Recreated per step so the clock opens on that step's time.
                key(step) {
                    val current = if (step == 0) startTime else endTime
                    val state = rememberTimePickerState(initialHour = current.hour, initialMinute = current.minute, is24Hour = false)
                    LaunchedEffect(state.hour, state.minute) {
                        val t = LocalTime.of(state.hour, state.minute)
                        if (step == 0) startTime = t else endTime = t
                    }
                    TimePicker(state = state)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = Ink) }
                    if (step == 0) {
                        TextButton(onClick = { goToEnd() }) { Text("Next", color = Ink, fontWeight = FontWeight.Bold) }
                    } else {
                        TextButton(onClick = { onConfirm(startTime, endTime) }) { Text("Done", color = Ink, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeStepChip(label: String, value: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (selected) Rose.mid else Cream)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) Rose.deep else Plum.deep.copy(alpha = 0.45f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSoft)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1)
    }
}

// ── Shared confirmation modal ────────────────────────────────────────────────

@Composable
private fun ConfirmDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    busy: Boolean = false,
    dismissLabel: String = "Cancel",
    content: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = CardFill,
        shape = RoundedCornerShape(20.dp),
        title = { Text(title, fontWeight = FontWeight.ExtraBold, color = Title) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { content() } },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (destructive) JournalPalette.Accent else Rose.mid,
                    contentColor = if (destructive) Color.White else Ink
                ),
                border = BorderStroke(1.5.dp, if (destructive) JournalPalette.Accent else Rose.deep)
            ) { Text(if (busy) "Working…" else confirmLabel, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(dismissLabel, color = Ink) } }
    )
}

private fun scheduleText(start: Long?, end: Long?): String {
    if (start == null || end == null) return ""
    val zone = ZoneId.systemDefault()
    val s = Instant.ofEpochMilli(start).atZone(zone)
    val e = Instant.ofEpochMilli(end).atZone(zone)
    val day = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    val time = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    return if (s.toLocalDate() == e.toLocalDate()) {
        "${s.format(day)} · ${s.format(time)} – ${e.format(time)}"
    } else {
        "${s.format(day)}, ${s.format(time)} → ${e.format(day)}, ${e.format(time)}"
    }
}