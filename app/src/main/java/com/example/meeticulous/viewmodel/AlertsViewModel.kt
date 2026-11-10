package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.example.meeticulous.data.EventAnnouncement
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AlertsViewModel : ViewModel() {
    private val _announcements = MutableStateFlow<List<EventAnnouncement>>(emptyList())
    val announcements: StateFlow<List<EventAnnouncement>> = _announcements

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private var listener: ListenerRegistration? = null

    init {
        listener = FirebaseFirestore.getInstance()
            .collection("announcements")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    _error.value = e.localizedMessage
                    return@addSnapshotListener
                }
                _error.value = null
                _announcements.value =
                    snapshot?.toObjects(EventAnnouncement::class.java) ?: emptyList()
            }
    }

    override fun onCleared() {
        listener?.remove()
    }
}