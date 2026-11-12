package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meeticulous.data.EventAnnouncement
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class AlertItem(val announcement: EventAnnouncement, val isRead: Boolean)

private data class AlertState(val read: Boolean, val deleted: Boolean)

/**
 * Announcements are shared by every participant, so "read" and "delete" are stored per user at
 * users/{uid}/alertState/{announcementId} = { read, deleted }. Deleting only hides an alert for
 * this user; the organizers' announcement document is never touched.
 */
class AlertsViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // All announcements from the organizers (unchanged from the original).
    private val _announcements = MutableStateFlow<List<EventAnnouncement>>(emptyList())
    val announcements: StateFlow<List<EventAnnouncement>> = _announcements

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)      // announcements listener
    private val stateError = MutableStateFlow<String?>(null)  // read/deleted-flags listener
    private val writeError = MutableStateFlow<String?>(null)

    /** Load error from either listener, or a rejected read/delete change. */
    val error: StateFlow<String?> =
        combine(_error, stateError, writeError) { a, s, w -> a ?: s ?: w }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Per-user read / deleted flags.
    private val states = MutableStateFlow<Map<String, AlertState>>(emptyMap())

    /** Announcements this user has not deleted, newest first, with their read flag. */
    val alerts: StateFlow<List<AlertItem>> =
        combine(_announcements, states) { list, st ->
            list.filter { st[it.id]?.deleted != true }
                .map { AlertItem(it, st[it.id]?.read == true) }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val unreadCount: StateFlow<Int> =
        alerts.map { list -> list.count { !it.isRead } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private var listener: ListenerRegistration? = null
    private var stateListener: ListenerRegistration? = null

    private fun stateCollection(): CollectionReference? =
        auth.currentUser?.uid?.let { db.collection("users").document(it).collection("alertState") }

    init {
        listener = db
            .collection("announcements")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, e ->
                _isLoading.value = false
                if (e != null) {
                    _error.value = e.localizedMessage
                    return@addSnapshotListener
                }
                _error.value = null
                _announcements.value =
                    snapshot?.toObjects(EventAnnouncement::class.java) ?: emptyList()
            }

        stateListener = stateCollection()?.addSnapshotListener { snap, e ->
            if (e != null) {
                stateError.value = e.localizedMessage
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

    private fun setState(ids: List<String>, fields: Map<String, Any>) {
        val col = stateCollection() ?: return
        ids.chunked(400).forEach { chunk -> // Firestore batches hold up to 500 writes
            val batch = db.batch()
            chunk.forEach { batch.set(col.document(it), fields, SetOptions.merge()) }
            batch.commit()
                .addOnSuccessListener { writeError.value = null }
                .addOnFailureListener { writeError.value = "That change was not saved. Try again." }
        }
    }

    fun markRead(id: String) = setState(listOf(id), mapOf("read" to true))

    fun delete(id: String) = setState(listOf(id), mapOf("read" to true, "deleted" to true))

    fun restore(id: String) = setState(listOf(id), mapOf("deleted" to false))

    fun deleteAll() =
        setState(alerts.value.map { it.announcement.id }, mapOf("read" to true, "deleted" to true))

    override fun onCleared() {
        listener?.remove()
        stateListener?.remove()
    }
}