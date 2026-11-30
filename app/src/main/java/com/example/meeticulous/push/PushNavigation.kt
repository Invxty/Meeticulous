package com.example.meeticulous.push

import android.content.Intent
import com.example.meeticulous.viewmodel.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Turns a notification tap into "open this screen".
object PushNavigation {
    private val _openAlerts = MutableStateFlow(false)
    val openAlerts: StateFlow<Boolean> = _openAlerts.asStateFlow()

    private val _openProgram = MutableStateFlow(false)
    val openProgram: StateFlow<Boolean> = _openProgram.asStateFlow()

    // Reads the extras that the notification tap put on the intent.
    fun handle(intent: Intent?) {
        val i = intent ?: return
        when (i.getStringExtra("screen")) {
            "alerts" -> {
                i.getStringExtra("eventId")?.let { SessionState.selectEvent(it) } // show that event
                _openAlerts.value = true
            }
            "program" -> _openProgram.value = true
        }
    }

    fun consumed() { _openAlerts.value = false }
    fun programConsumed() { _openProgram.value = false }
}
