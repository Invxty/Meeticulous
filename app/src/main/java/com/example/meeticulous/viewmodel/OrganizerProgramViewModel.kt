package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.example.meeticulous.data.EventActivity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Activities of the events the organizer owns (not the events they joined as an attendee).
 * One listener per event, each a plain whereEqualTo("eventId", id) query, merged here.
 */
class OrganizerProgramViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()
    private val listeners = mutableListOf<ListenerRegistration>()
    private val byEvent = mutableMapOf<String, List<Pair<String, EventActivity>>>()
    private var attachedIds: List<String> = emptyList()

    private val _activities = MutableStateFlow<List<Pair<String, EventActivity>>>(emptyList())
    val activities: StateFlow<List<Pair<String, EventActivity>>> = _activities.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** Call whenever the list of owned event ids changes. Does nothing if the ids are the same. */
    fun attach(ids: List<String>) {
        if (ids == attachedIds) return
        attachedIds = ids
        listeners.forEach { it.remove() }
        listeners.clear()
        byEvent.clear()
        _activities.value = emptyList()
        _error.value = null

        ids.forEach { id ->
            listeners += db.collection("activities")
                .whereEqualTo("eventId", id)
                .addSnapshotListener { snapshot, e ->
                    if (e != null) {
                        _error.value = e.localizedMessage ?: "Could not load the program."
                        return@addSnapshotListener
                    }
                    byEvent[id] = snapshot?.documents.orEmpty().mapNotNull { doc ->
                        doc.toObject(EventActivity::class.java)?.let { doc.id to it }
                    }
                    _activities.value = byEvent.values.flatten()
                }
        }
    }

    override fun onCleared() {
        listeners.forEach { it.remove() }
        listeners.clear()
    }
}