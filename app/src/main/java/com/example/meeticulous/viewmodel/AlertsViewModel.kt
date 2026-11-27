package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meeticulous.data.EventAnnouncement
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AlertItem(val announcement: EventAnnouncement, val isRead: Boolean)

private data class AlertState(val read: Boolean, val deleted: Boolean)

/**
 * Announcements from ALL shown events are merged. "Read" and "delete" are stored per user at
 * users/{uid}/alertState/{announcementId} = { read, deleted }. Deleting only hides an alert for
 * this user; the organizers' announcement document is never touched.
 */
class AlertsViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val _announcements = MutableStateFlow<List<EventAnnouncement>>(emptyList())
    val announcements: StateFlow<List<EventAnnouncement>> = _announcements

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)      // announcements listeners
    private val stateError = MutableStateFlow<String?>(null)  // read/deleted-flags listener
    private val writeError = MutableStateFlow<String?>(null)

    val error: StateFlow<String?> =
        combine(_error, stateError, writeError) { a, s, w -> a ?: s ?: w }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val states = MutableStateFlow<Map<String, AlertState>>(emptyMap())

    val alerts: StateFlow<List<AlertItem>> =
        combine(_announcements, states) { list, st ->
            list.filter { st[it.id]?.deleted != true }
                .map { AlertItem(it, st[it.id]?.read == true) }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val unreadCount: StateFlow<Int> =
        alerts.map { list -> list.count { !it.isRead } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    // One announcements listener per event (plain whereEqualTo, which the rules accept).
    private val listeners = mutableListOf<ListenerRegistration>()
    private val byEvent = mutableMapOf<String, List<EventAnnouncement>>()
    private val errors = mutableMapOf<String, String>()
    private val loaded = mutableSetOf<String>()
    private val membershipChecks = mutableSetOf<String>()
    private var stateListener: ListenerRegistration? = null

    private fun stateCollection(): CollectionReference? =
        auth.currentUser?.uid?.let { db.collection("users").document(it).collection("alertState") }

    init {
        // Rebuild the listeners whenever the set of shown events changes.
        viewModelScope.launch { SessionState.targetEventIds.collect { attachAnnouncements(it) } }

        stateListener = stateCollection()?.addSnapshotListener { snap, e ->
            if (e != null) {
                stateError.value = "Could not read your saved alert status: ${e.localizedMessage}"
                return@addSnapshotListener
            }
            stateError.value = null
            states.value = snap?.documents?.associate {
                it.id to AlertState(
                    read = it.getBoolean("read") == true,
                    deleted = it.getBoolean("deleted") == true
                )
            } ?: emptyMap()
        }
    }

    private fun attachAnnouncements(ids: List<String>) {
        listeners.forEach { it.remove() }
        listeners.clear()
        byEvent.clear(); errors.clear(); loaded.clear()
        _announcements.value = emptyList()
        _error.value = null
        _isLoading.value = ids.isNotEmpty()

        ids.forEach { id ->
            listeners += db.collection("announcements")
                .whereEqualTo("eventId", id)
                .addSnapshotListener { snapshot, e ->
                    loaded += id
                    _isLoading.value = loaded.size < ids.size
                    if (e != null) {
                        errors[id] = "Could not load alerts for one of your events: ${e.localizedMessage ?: "permission denied"}"
                        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            removeStaleJoinedEvent(id)
                        }
                    } else {
                        errors.remove(id)
                        byEvent[id] = snapshot?.toObjects(EventAnnouncement::class.java) ?: emptyList()
                    }
                    _error.value = errors.values.firstOrNull()
                    // Newest first across all events, sorted in the app (no index needed).
                    _announcements.value = byEvent.values.flatten()
                        .sortedByDescending { it.timestamp?.toDate()?.time ?: 0L }
                }
        }
    }

    private fun removeStaleJoinedEvent(eventId: String) {
        val uid = auth.currentUser?.uid ?: return
        if (!membershipChecks.add(eventId)) return

        db.collection("events").document(eventId).collection("members").document(uid).get()
            .addOnSuccessListener { membership ->
                if (membership.exists()) {
                    membershipChecks.remove(eventId)
                    return@addOnSuccessListener
                }

                db.collection("users").document(uid).collection("joinedEvents").document(eventId).delete()
                    .addOnSuccessListener {
                        byEvent.remove(eventId)
                        errors.remove(eventId)
                        _error.value = errors.values.firstOrNull()
                        _announcements.value = byEvent.values.flatten()
                            .sortedByDescending { it.timestamp?.toDate()?.time ?: 0L }
                        membershipChecks.remove(eventId)
                    }
                    .addOnFailureListener {
                        stateError.value = "This event is no longer accessible, but could not be removed from your event list."
                        membershipChecks.remove(eventId)
                    }
            }
            .addOnFailureListener { membershipChecks.remove(eventId) }
    }

    private fun setState(ids: List<String>, fields: Map<String, Any>) {
        val col = stateCollection() ?: return
        ids.chunked(400).forEach { chunk -> // Firestore batches hold up to 500 writes
            val batch = db.batch()
            chunk.forEach { batch.set(col.document(it), fields, SetOptions.merge()) }
            batch.commit()
                .addOnSuccessListener { writeError.value = null }
                .addOnFailureListener {
                    writeError.value = "Your alert status could not be saved: ${it.localizedMessage ?: "permission denied"}"
                }
        }
    }

    fun markRead(id: String) = setState(listOf(id), mapOf("read" to true))

    fun delete(id: String) = setState(listOf(id), mapOf("read" to true, "deleted" to true))

    fun restore(id: String) = setState(listOf(id), mapOf("deleted" to false))

    fun deleteAll() =
        setState(alerts.value.map { it.announcement.id }, mapOf("read" to true, "deleted" to true))

    override fun onCleared() {
        listeners.forEach { it.remove() }
        stateListener?.remove()
    }
}