package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Date

data class OrganizerEntry(
    val uid: String,
    val name: String,
    val isCreator: Boolean,
    val joinedAt: Date? = null
)

/**
 * Organizers of the managed event (SessionState.managedEventId):
 *  - the creator, taken from events/<id>.organizerId (the "organizer" field is their display name), and
 *  - everyone who joined with the admin code, stored at events/<id>/admins/<uid>.
 * Only the creator can remove an organizer (the Firestore rules enforce this too).
 */
class OrganizersViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val creatorId = MutableStateFlow<String?>(null)
    private val creatorName = MutableStateFlow("")
    private val admins = MutableStateFlow<List<OrganizerEntry>>(emptyList())

    val organizers: StateFlow<List<OrganizerEntry>> =
        combine(creatorId, creatorName, admins) { cid, cname, list ->
            val me = auth.currentUser
            val creator = cid?.let {
                val name = cname.ifBlank {
                    if (it == me?.uid) me.displayName.orEmpty().ifBlank { "You" } else "Event creator"
                }
                OrganizerEntry(it, name, isCreator = true)
            }
            val others = list
                .filter { it.uid != cid }
                .sortedWith(compareBy({ it.joinedAt ?: Date(Long.MAX_VALUE) }, { it.name.lowercase() }))
            listOfNotNull(creator) + others
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** True only for the person who created the event. */
    val isCreator: StateFlow<Boolean> =
        creatorId.map { it != null && it == auth.currentUser?.uid }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val currentUid: String? get() = auth.currentUser?.uid

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var eventListener: ListenerRegistration? = null
    private var adminsListener: ListenerRegistration? = null

    init {
        viewModelScope.launch { SessionState.managedEventId.collect { attach(it) } }
    }

    private fun attach(eventId: String?) {
        eventListener?.remove(); adminsListener?.remove()
        eventListener = null; adminsListener = null
        creatorId.value = null
        creatorName.value = ""
        admins.value = emptyList()
        _error.value = null
        if (eventId == null) return

        val eventRef = db.collection("events").document(eventId)
        eventListener = eventRef.addSnapshotListener { snap, e ->
            if (e != null) { _error.value = e.localizedMessage; return@addSnapshotListener }
            creatorId.value = snap?.getString("organizerId")
            creatorName.value = snap?.getString("organizer").orEmpty().trim()
        }
        adminsListener = eventRef.collection("admins").addSnapshotListener { snap, e ->
            if (e != null) { _error.value = e.localizedMessage; return@addSnapshotListener }
            admins.value = snap?.documents.orEmpty().map { d ->
                OrganizerEntry(
                    uid = d.id,
                    name = d.getString("name").orEmpty().ifBlank { "Organizer" },
                    isCreator = false,
                    joinedAt = d.getTimestamp("joinedAt")?.toDate()
                )
            }
        }
    }

    /** Removes an organizer. Creator only; the creator themself can't be removed. [onDone] gets an error or null. */
    fun remove(uid: String, onDone: (String?) -> Unit) {
        val eventId = SessionState.managedEventId.value ?: return onDone("No event selected.")
        if (!isCreator.value) return onDone("Only the event creator can remove organizers.")
        if (uid == creatorId.value) return onDone("The creator can't be removed.")
        if (_busy.value) return
        _busy.value = true
        val adminRef = db.collection("events").document(eventId).collection("admins").document(uid)
        val joinedRef = db.collection("users").document(uid).collection("joinedEvents").document(eventId)
        joinedRef.get()
            .addOnSuccessListener { joinedEntry ->
                val batch = db.batch()
                batch.delete(adminRef)
                if (joinedEntry.getBoolean("isAttendee") == true) {
                    batch.update(joinedRef, "isCollaborator", false)
                } else if (joinedEntry.exists()) {
                    batch.delete(joinedRef)
                }
                batch.commit()
                    .addOnSuccessListener { _busy.value = false; onDone(null) }
                    .addOnFailureListener {
                        _busy.value = false
                        onDone(it.localizedMessage ?: "Couldn't remove this organizer. Try again.")
                    }
            }
            .addOnFailureListener {
                _busy.value = false
                onDone(it.localizedMessage ?: "Couldn't remove this organizer. Try again.")
            }
    }

    override fun onCleared() {
        eventListener?.remove()
        adminsListener?.remove()
        super.onCleared()
    }
}