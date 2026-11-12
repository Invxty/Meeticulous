package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.example.meeticulous.data.EventAnnouncement
import com.example.meeticulous.data.EventActivity
import com.example.meeticulous.data.EventInfo
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class HomeViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()

    private val _event = MutableStateFlow<EventInfo?>(null)
    val event: StateFlow<EventInfo?> = _event

    private val _activities = MutableStateFlow<List<EventActivity>>(emptyList())
    val activities: StateFlow<List<EventActivity>> = _activities

    private val _announcements = MutableStateFlow<List<EventAnnouncement>>(emptyList())
    val announcements: StateFlow<List<EventAnnouncement>> = _announcements

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val listeners = mutableListOf<ListenerRegistration>()

    init {
        listeners += db.collection("events").limit(1)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    _error.value = e.localizedMessage
                    return@addSnapshotListener
                }
                _event.value = snapshot?.toObjects(EventInfo::class.java)?.firstOrNull()
            }

        listeners += db.collection("activities").orderBy("startTime")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    _error.value = e.localizedMessage
                    return@addSnapshotListener
                }
                _activities.value =
                    snapshot?.toObjects(EventActivity::class.java) ?: emptyList()
            }

        listeners += db.collection("announcements")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(3)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    _error.value = e.localizedMessage
                    return@addSnapshotListener
                }
                _announcements.value =
                    snapshot?.toObjects(EventAnnouncement::class.java) ?: emptyList()
            }
    }

    override fun onCleared() {
        listeners.forEach { it.remove() }
    }
}