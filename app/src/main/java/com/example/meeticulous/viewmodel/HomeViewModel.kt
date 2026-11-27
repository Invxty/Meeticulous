package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meeticulous.data.EventInfo
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class HomeViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()

    private val _events = MutableStateFlow<List<EventInfo>>(emptyList())
    val events: StateFlow<List<EventInfo>> = _events

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val listeners = mutableListOf<ListenerRegistration>()
    private val eventsById = mutableMapOf<String, EventInfo>()
    private val errors = mutableMapOf<String, String>()

    init {
        viewModelScope.launch {
            SessionState.targetEventIds.collect { attach(it) }
        }
    }

    private fun attach(eventIds: List<String>) {
        listeners.forEach { it.remove() }
        listeners.clear()
        eventsById.clear()
        errors.clear()
        publish()

        eventIds.forEach { eventId ->
            listeners += db.collection("events").document(eventId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        errors[eventId] = error.localizedMessage ?: "Could not load the event."
                        if (error.code ==
                            com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
                        ) {
                            eventsById.remove(eventId)
                        }
                    } else {
                        errors.remove(eventId)
                        val event = snapshot?.toObject(EventInfo::class.java)
                        if (event == null) {
                            eventsById.remove(eventId)
                        } else {
                            eventsById[eventId] = event
                        }
                    }
                    publish()
                }
        }
    }

    private fun publish() {
        _events.value = eventsById.values.sortedBy { it.date?.toDate()?.time ?: Long.MAX_VALUE }
        _error.value = errors.values.firstOrNull()
    }

    override fun onCleared() {
        listeners.forEach { it.remove() }
        super.onCleared()
    }
}
