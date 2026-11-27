package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.example.meeticulous.data.EventInfo
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class JoinedEvent(
    val eventId: String,
    val name: String,
    val venue: String,
    val dateMillis: Long?,
)

class EventListViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val _owned = MutableStateFlow<List<EventInfo>>(emptyList())
    val owned: StateFlow<List<EventInfo>> = _owned.asStateFlow()

    private val _collaborated = MutableStateFlow<List<EventInfo>>(emptyList())
    val collaborated: StateFlow<List<EventInfo>> = _collaborated.asStateFlow()

    private val _joined = MutableStateFlow<List<JoinedEvent>>(emptyList())
    val joined: StateFlow<List<JoinedEvent>> = _joined.asStateFlow()

    private val listeners = mutableListOf<ListenerRegistration>()

    fun start() {
        if (listeners.isNotEmpty()) return
        val uid = auth.currentUser?.uid ?: return

        listeners += db.collection("events").whereEqualTo("organizerId", uid)
            .addSnapshotListener { snap, e ->
                if (e != null) return@addSnapshotListener
                _owned.value = (snap?.toObjects(EventInfo::class.java) ?: emptyList())
                    .sortedBy { it.date?.toDate()?.time ?: Long.MAX_VALUE }
            }

        listeners += db.collection("users").document(uid).collection("joinedEvents")
            .addSnapshotListener { snap, e ->
                if (e != null) return@addSnapshotListener
                val entries = snap?.documents.orEmpty()
                _collaborated.value = entries
                    .filter { it.getBoolean("isCollaborator") == true }
                    .map { d ->
                        EventInfo(
                            id = d.getString("eventId") ?: d.id,
                            name = d.getString("name").orEmpty(),
                            venue = d.getString("venue").orEmpty(),
                            date = d.getTimestamp("date")
                        )
                    }
                    .sortedBy { it.date?.toDate()?.time ?: Long.MAX_VALUE }
                _joined.value = entries
                    .filter { entry ->
                        entry.getBoolean("isAttendee") == true ||
                            (entry.getBoolean("isAttendee") == null && entry.getBoolean("isCollaborator") != true)
                    }
                    .map { d ->
                        JoinedEvent(
                            eventId = d.id,
                            name = d.getString("name").orEmpty(),
                            venue = d.getString("venue").orEmpty(),
                            dateMillis = d.getTimestamp("date")?.toDate()?.time
                        )
                    }
                    .sortedBy { it.dateMillis ?: Long.MAX_VALUE }
                SessionState.setJoined(_joined.value)
            }
    }

    fun leaveCollaboratedEvent(eventId: String, onResult: (String?) -> Unit) {
        val uid = auth.currentUser?.uid ?: return onResult("Sign in to leave this event.")
        val joinedRef = db.collection("users").document(uid).collection("joinedEvents").document(eventId)
        joinedRef.get()
            .addOnSuccessListener { entry ->
                val batch = db.batch()
                batch.delete(db.collection("events").document(eventId).collection("admins").document(uid))
                if (entry.getBoolean("isAttendee") == true) {
                    batch.update(joinedRef, "isCollaborator", false)
                } else {
                    batch.delete(joinedRef)
                }
                batch.commit()
                    .addOnSuccessListener { onResult(null) }
                    .addOnFailureListener { onResult(it.localizedMessage ?: "Couldn't leave this event.") }
            }
            .addOnFailureListener { onResult(it.localizedMessage ?: "Couldn't check your event membership.") }
    }

    fun stop() {
        listeners.forEach { it.remove() }
        listeners.clear()
        _owned.value = emptyList()
        _collaborated.value = emptyList()
        _joined.value = emptyList()
        SessionState.clearJoined()
    }

    override fun onCleared() {
        stop()
        super.onCleared()
    }
}