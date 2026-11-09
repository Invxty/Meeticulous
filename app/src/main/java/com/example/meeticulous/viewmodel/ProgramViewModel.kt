package com.example.meeticulous.viewmodel


import androidx.lifecycle.ViewModel
import com.example.meeticulous.data.EventActivity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class ProgramViewModel : ViewModel() {
    private val _activities = MutableStateFlow<List<EventActivity>>(emptyList())
    val activities: StateFlow<List<EventActivity>> = _activities

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private var listener: ListenerRegistration? = null

    init {
        listener = FirebaseFirestore.getInstance()
            .collection("activities")
            .orderBy("startTime")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    _error.value = e.localizedMessage
                    return@addSnapshotListener
                }
                _error.value = null
                _activities.value =
                    snapshot?.toObjects(EventActivity::class.java) ?: emptyList()
            }
    }

    override fun onCleared() {
        listener?.remove()
    }
}