package com.example.meeticulous.ui.organizer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.VanillaCream
import com.example.meeticulous.viewmodel.CreateEventViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private val Ink = JournalPalette.Ink
private val InkSoft = JournalPalette.InkSoft
private val Title = JournalPalette.Title        // Rosewood
private val Cream = JournalPalette.Cream        // screen background
private val CardFill = JournalPalette.Card      // vanilla

private enum class TimeTarget { START, END }

/** How much the calendar and clock are scaled down. Lower = smaller dialogs. */
private const val PICKER_SCALE = 0.8f

/**
 * Create-event form. Lives inside MeeticulousApp's Scaffold, so the top bar supplies the title and
 * the back arrow. [onCreated] receives the new event's id.
 *
 * Field order follows how people describe an event: what and who (name, organizer), when (date,
 * start and end time), where (venue), then the free-text description last.
 * Required: name, date, start and end time, venue. Organizer and description are optional.
 */
@Composable
fun CreateEventScreen(
    onCreated: (String) -> Unit,
    vm: CreateEventViewModel = viewModel()
) {
    var name by remember { mutableStateOf("") }
    var organizer by remember { mutableStateOf("") }
    var dateMillis by remember { mutableStateOf<Long?>(null) }
    var startMinutes by remember { mutableStateOf<Int?>(null) } // minutes after midnight
    var endMinutes by remember { mutableStateOf<Int?>(null) }
    var venue by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var showPicker by remember { mutableStateOf(false) }
    var timeTarget by remember { mutableStateOf<TimeTarget?>(null) }

    val saving by vm.saving.collectAsState()
    val error by vm.error.collectAsState()
    val dateFormat = remember { SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()) }
    val fieldShape = RoundedCornerShape(12.dp)

    val start = startMinutes
    val end = endMinutes
    val timeOrderError = start != null && end != null && end <= start
    // Nothing can be scheduled in the past: a start that has already gone by today is blocked too.
    val pickedDay = dateMillis
    val startInPast = pickedDay != null && start != null &&
            atTime(pickedDay, start) <= System.currentTimeMillis()
    val canCreate = !saving &&
            name.isNotBlank() &&
            venue.isNotBlank() &&
            dateMillis != null &&
            start != null && end != null && !timeOrderError && !startInPast

    Column(
        Modifier
            .fillMaxSize()
            .background(Cream)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "Event details",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Title
            )
            Text("You can add the program and announcements after.", color = InkSoft)
        }

        // 1. What
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(80); vm.clearError() },
            label = { Text("Event name *") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            colors = fieldColors(),
            shape = fieldShape,
            modifier = Modifier.fillMaxWidth()
        )

        // 2. Who
        OutlinedTextField(
            value = organizer,
            onValueChange = { organizer = it.take(80) },
            label = { Text("Organizer") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            colors = fieldColors(),
            shape = fieldShape,
            modifier = Modifier.fillMaxWidth()
        )

        // 3. When: date opens a calendar dialog, times open a clock dialog.
        PickerField(
            text = dateMillis?.let { dateFormat.format(it) },
            placeholder = "Event date *",
            onClick = { showPicker = true },
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            PickerField(
                text = start?.let(::formatMinutes),
                placeholder = "Start time *",
                onClick = { timeTarget = TimeTarget.START },
                modifier = Modifier.weight(1f)
            )
            PickerField(
                text = end?.let(::formatMinutes),
                placeholder = "End time *",
                onClick = { timeTarget = TimeTarget.END },
                modifier = Modifier.weight(1f)
            )
        }
        val timeMessage = when {
            startInPast -> "That start time has already passed."
            timeOrderError -> "End time must be after the start time."
            else -> null
        }
        timeMessage?.let {
            Text(it, color = JournalPalette.Accent, fontWeight = FontWeight.Bold)
        }

        // 4. Where
        OutlinedTextField(
            value = venue,
            onValueChange = { venue = it.take(80) },
            label = { Text("Venue *") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            colors = fieldColors(),
            shape = fieldShape,
            modifier = Modifier.fillMaxWidth()
        )

        // 5. More about it
        OutlinedTextField(
            value = description,
            onValueChange = { description = it.take(500) },
            label = { Text("Description") },
            minLines = 3,
            maxLines = 6,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            colors = fieldColors(),
            shape = fieldShape,
            modifier = Modifier.fillMaxWidth()
        )

        error?.let {
            Text(it, color = JournalPalette.Accent, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(4.dp))
        Button(
            onClick = {
                val day = dateMillis
                if (day != null && start != null && end != null) {
                    vm.create(
                        name, organizer, venue, description,
                        day, atTime(day, start), atTime(day, end),
                        onCreated
                    )
                }
            },
            enabled = canCreate,
            colors = ButtonDefaults.buttonColors(
                containerColor = Title,
                contentColor = VanillaCream,
                disabledContainerColor = Title.copy(alpha = 0.35f),
                disabledContentColor = VanillaCream
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = VanillaCream)
            else Text("Create event", fontWeight = FontWeight.Bold)
        }
    }

    if (showPicker) {
        DateDialog(
            initialUtcMillis = dateMillis?.let { localToUtcPicker(it) },
            onConfirm = { utc -> dateMillis = utcPickerToLocalNoon(utc) },
            onDismiss = { showPicker = false }
        )
    }

    timeTarget?.let { target ->
        key(target) {
            val isStart = target == TimeTarget.START
            TimeDialog(
                title = if (isStart) "Start time" else "End time",
                // End time opens one hour after the start when nothing is chosen yet.
                initialMinutes = if (isStart) startMinutes ?: defaultStartMinutes(dateMillis)
                else endMinutes ?: startMinutes?.let { (it + 60).coerceAtMost(23 * 60 + 59) },
                confirmLabel = if (isStart) "Next" else "OK",
                onConfirm = { minutes ->
                    if (isStart) {
                        startMinutes = minutes
                        timeTarget = TimeTarget.END   // go straight on to the end time
                    } else {
                        endMinutes = minutes
                        timeTarget = null
                    }
                },
                onDismiss = { timeTarget = null }
            )
        }
    }
}

/** Outlined button styled like the text fields; shows [placeholder] until a value is picked. */
@Composable
private fun PickerField(
    text: String?,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = CardFill,
            contentColor = if (text == null) InkSoft else Ink
        ),
        border = BorderStroke(1.dp, Title.copy(alpha = 0.35f)),
        modifier = modifier.heightIn(min = 56.dp)
    ) {
        Text(
            text ?: placeholder,
            textAlign = TextAlign.Start,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Draws [content] at [PICKER_SCALE] and reports the smaller size to the layout, so the dialog really
 * shrinks (a plain scale would leave the old empty space). Touch still lands on the right spot.
 * Pass [naturalWidth] for content that is designed for a fixed width, like the calendar.
 */
@Composable
private fun Shrunk(naturalWidth: Dp? = null, content: @Composable () -> Unit) {
    Layout(
        content = {
            Box(
                Modifier.graphicsLayer {
                    scaleX = PICKER_SCALE
                    scaleY = PICKER_SCALE
                    transformOrigin = TransformOrigin(0f, 0f)
                }
            ) { content() }
        }
    ) { measurables, _ ->
        val w = naturalWidth?.roundToPx()
        val placeable = measurables.first().measure(
            if (w != null) Constraints(minWidth = w, maxWidth = w) else Constraints()
        )
        layout(
            (placeable.width * PICKER_SCALE).roundToInt(),
            (placeable.height * PICKER_SCALE).roundToInt()
        ) { placeable.placeRelative(0, 0) }
    }
}

/** Small calendar dialog: just the month grid, no big header. */
@Composable
private fun DateDialog(
    initialUtcMillis: Long?,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val todayUtc = remember { localToUtcPicker(System.currentTimeMillis()) }
    val thisYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialUtcMillis,
        yearRange = thisYear..(thisYear + 5),
        // Past days are greyed out and can't be picked.
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtc
            override fun isSelectableYear(year: Int) = year >= thisYear
        }
    )
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CardFill,
            tonalElevation = 6.dp,
            modifier = Modifier.width(360.dp * PICKER_SCALE + 24.dp) // scaled calendar + 12dp padding each side
        ) {
            Column(Modifier.padding(12.dp)) {
                Shrunk(naturalWidth = 360.dp) {
                    DatePicker(
                        state = state,
                        title = null,
                        headline = null,
                        showModeToggle = false,
                        colors = DatePickerDefaults.colors(
                            containerColor = CardFill,
                            titleContentColor = Ink,
                            headlineContentColor = Ink,
                            weekdayContentColor = InkSoft,
                            subheadContentColor = Ink,
                            yearContentColor = Ink,
                            currentYearContentColor = Title,
                            selectedYearContentColor = CardFill,
                            selectedYearContainerColor = Title,
                            dayContentColor = Ink,
                            disabledDayContentColor = InkSoft.copy(alpha = 0.5f),
                            selectedDayContentColor = CardFill,
                            disabledSelectedDayContentColor = CardFill.copy(alpha = 0.65f),
                            selectedDayContainerColor = Title,
                            disabledSelectedDayContainerColor = Title.copy(alpha = 0.45f),
                            todayContentColor = Title,
                            todayDateBorderColor = Title,
                            dayInSelectionRangeContentColor = Ink,
                            dayInSelectionRangeContainerColor = Title.copy(alpha = 0.15f),
                            dividerColor = Title.copy(alpha = 0.2f)
                        )
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = InkSoft) }
                    TextButton(onClick = {
                        state.selectedDateMillis?.let(onConfirm)
                        onDismiss()
                    }) { Text("OK", color = Title, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

/** Small clock dialog in the journal palette. Opens on 9:00 AM when [initialMinutes] is null. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(
    title: String,
    initialMinutes: Int?,
    confirmLabel: String,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val initial = initialMinutes ?: (9 * 60)
    val state = rememberTimePickerState(
        initialHour = initial / 60,
        initialMinute = initial % 60,
        is24Hour = false
    )
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CardFill,
            tonalElevation = 6.dp,
            modifier = Modifier.width(280.dp * PICKER_SCALE + 40.dp) // scaled clock + 20dp padding each side
        ) {
            Column(
                Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Title,
                    modifier = Modifier.fillMaxWidth()
                )
                Shrunk {
                    TimePicker(state = state, colors = TimePickerDefaults.colors(selectorColor = Title))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = InkSoft) }
                    TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                        Text(confirmLabel, color = Title, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** Where the start clock opens: the next quarter hour if the event is today, otherwise 9:00 AM. */
private fun defaultStartMinutes(dayMillis: Long?): Int {
    val now = Calendar.getInstance()
    val isToday = dayMillis != null && Calendar.getInstance().apply { timeInMillis = dayMillis }.let {
        it.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                it.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    }
    if (!isToday) return 9 * 60
    val m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    return ((m / 15 + 1) * 15).coerceAtMost(23 * 60 + 59)
}

/** 14:05 -> "2:05 PM" */
private fun formatMinutes(minutes: Int): String {
    val h24 = minutes / 60
    val m = minutes % 60
    val h12 = (h24 + 11) % 12 + 1
    return "%d:%02d %s".format(Locale.getDefault(), h12, m, if (h24 < 12) "AM" else "PM")
}

/** The chosen day (stored at local noon) with the clock set to [minutes] after midnight. */
private fun atTime(dayMillis: Long, minutes: Int): Long =
    Calendar.getInstance().apply {
        timeInMillis = dayMillis
        set(Calendar.HOUR_OF_DAY, minutes / 60)
        set(Calendar.MINUTE, minutes % 60)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

// The date picker works in UTC midnight. Store the chosen day as local noon so it never shifts
// to the previous or next day when shown in the phone's time zone.
private fun utcPickerToLocalNoon(utcMillis: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    return Calendar.getInstance().apply {
        clear()
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 12, 0, 0)
    }.timeInMillis
}

private fun localToUtcPicker(localMillis: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = localMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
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