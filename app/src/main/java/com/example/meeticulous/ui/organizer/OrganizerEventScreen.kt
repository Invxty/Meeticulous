package com.example.meeticulous.ui.organizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.meeticulous.ui.theme.JournalPalette

private val InkSoft = JournalPalette.InkSoft
private val Title = JournalPalette.Title
private val Cream = JournalPalette.Cream
private val CardFill = JournalPalette.Card

/**
 * Organizer version of the events screen (the calendar button in the top bar).
 * Attendees see "Join an event" here; organizers see Create and Organize.
 */
@Composable
fun OrganizerEventsScreen(
    onCreate: () -> Unit,
    onManage: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Cream)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Organizer",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = Title
        )
        ActionCard("Create an event", "Set up a new event and build its program.", onCreate)
        ActionCard("Organize my events", "Edit details and activities and share the join code for events you created.", onManage)
    }
}

@Composable
private fun ActionCard(title: String, description: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardFill)
            .border(1.dp, Title.copy(alpha = 0.25f), shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = JournalPalette.Ink)
        Text(description, color = InkSoft)
    }
}