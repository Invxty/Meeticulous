package com.example.meeticulous.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.viewmodel.ProgramViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProgramScreen(vm: ProgramViewModel = viewModel()) {
    val activities by vm.activities.collectAsState()
    val error by vm.error.collectAsState()
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    when {
        error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(error ?: "", color = MaterialTheme.colorScheme.error)
        }
        activities.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No activities yet")
        }
        else -> LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(activities) { a ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(a.title, style = MaterialTheme.typography.titleMedium)
                        val start = a.startTime?.toDate()?.let { timeFormat.format(it) } ?: ""
                        val end = a.endTime?.toDate()?.let { timeFormat.format(it) } ?: ""
                        Text("$start - $end")
                        Text(a.venue)
                        if (a.speaker.isNotBlank()) Text("Speaker: ${a.speaker}")
                    }
                }
            }
        }
    }
}