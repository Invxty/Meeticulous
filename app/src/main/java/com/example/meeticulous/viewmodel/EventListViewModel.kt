package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.example.meeticulous.data.EventInfo
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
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
    private val joinedEventListeners = mutableMapOf<String, ListenerRegistration>()
    private val attendeeMembershipListeners = mutableMapOf<String, ListenerRegistration>()
    private val collaboratorMembershipListeners = mutableMapOf<String, ListenerRegistration>()
    private val missingEventIds = mutableSetOf<String>()
    private var joinedEntries = emptyList<com.google.firebase.firestore.DocumentSnapshot>()

    fun start() {
        if (listeners.isNotEmpty()) return
        val uid = auth.currentUser?.uid ?: return

        listeners += db.collection("events").whereEqualTo("organizerId", uid)
            .addSnapshotListener { snap, e ->
                if (e != null) return@addSnapshotListener
                val previousOwnedIds = _owned.value.mapTo(mutableSetOf()) { it.id }
                val owned = (snap?.toObjects(EventInfo::class.java) ?: emptyList())
                    .sortedBy { it.date?.toDate()?.time ?: Long.MAX_VALUE }
                _owned.value = owned
                val managedId = SessionState.managedEventId.value
                if (managedId != null && managedId in previousOwnedIds && owned.none { it.id == managedId }) {
                    SessionState.manageEvent(null)
                }
            }

        listeners += db.collection("users").document(uid).collection("joinedEvents")
            .addSnapshotListener { snap, e ->
                if (e != null) return@addSnapshotListener
                joinedEntries = snap?.documents.orEmpty()
                val eventIds = joinedEntries.mapTo(mutableSetOf()) { it.getString("eventId") ?: it.id }

                (joinedEventListeners.keys - eventIds).forEach { eventId ->
                    joinedEventListeners.remove(eventId)?.remove()
                    attendeeMembershipListeners.remove(eventId)?.remove()
                    collaboratorMembershipListeners.remove(eventId)?.remove()
                    missingEventIds.remove(eventId)
                }

                eventIds.forEach { eventId ->
                    if (eventId !in joinedEventListeners) {
                        joinedEventListeners[eventId] = db.collection("events").document(eventId)
                            .addSnapshotListener { event, eventError ->
                                if (joinedEntries.none { (it.getString("eventId") ?: it.id) == eventId }) {
                                    return@addSnapshotListener
                                }
                                if (eventError != null) {
                                    if (eventError.code ==
                                        com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
                                    ) {
                                        removeUnavailableJoinedEvent(eventId)
                                    }
                                    return@addSnapshotListener
                                }

                                if (event?.exists() == true) {
                                    missingEventIds.remove(eventId)
                                } else {
                                    removeUnavailableJoinedEvent(eventId)
                                    return@addSnapshotListener
                                }
                                val visibleEntries = joinedEntries.filter { entry ->
                                    (entry.getString("eventId") ?: entry.id) !in missingEventIds
                                }
                                publishJoinedEntries(visibleEntries)
                            }
                    }

                    val isAttendee = joinedEntries.any { entry ->
                        (entry.getString("eventId") ?: entry.id) == eventId &&
                            (entry.getBoolean("isAttendee") == true ||
                                (entry.getBoolean("isAttendee") == null && entry.getBoolean("isCollaborator") != true))
                    }
                    if (isAttendee && eventId !in attendeeMembershipListeners) {
                        val uid = auth.currentUser?.uid ?: return@forEach
                        attendeeMembershipListeners[eventId] = db.collection("events").document(eventId)
                            .collection("members").document(uid)
                            .addSnapshotListener { membership, membershipError ->
                                if (joinedEntries.none { (it.getString("eventId") ?: it.id) == eventId }) {
                                    return@addSnapshotListener
                                }
                                if (membershipError != null) {
                                    if (membershipError.code ==
                                        com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
                                    ) {
                                        handleRemovedAttendee(eventId)
                                    }
                                    return@addSnapshotListener
                                }
                                if (membership?.exists() == false && membership.metadata.isFromCache.not()) {
                                    handleRemovedAttendee(eventId)
                                }
                            }
                    } else if (!isAttendee) {
                        attendeeMembershipListeners.remove(eventId)?.remove()
                    }

                    val isCollaborator = joinedEntries.any { entry ->
                        (entry.getString("eventId") ?: entry.id) == eventId &&
                            entry.getBoolean("isCollaborator") == true
                    }
                    if (isCollaborator && eventId !in collaboratorMembershipListeners) {
                        val collaboratorUid = auth.currentUser?.uid ?: return@forEach
                        collaboratorMembershipListeners[eventId] = db.collection("events").document(eventId)
                            .collection("admins").document(collaboratorUid)
                            .addSnapshotListener { admin, adminError ->
                                if (joinedEntries.none {
                                        (it.getString("eventId") ?: it.id) == eventId &&
                                            it.getBoolean("isCollaborator") == true
                                    }
                                ) return@addSnapshotListener
                                if (adminError != null) {
                                    if (adminError.code ==
                                        com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
                                    ) {
                                        handleRemovedCollaborator(eventId)
                                    }
                                    return@addSnapshotListener
                                }
                                if (admin?.exists() == false && admin.metadata.isFromCache.not()) {
                                    handleRemovedCollaborator(eventId)
                                }
                            }
                    } else if (!isCollaborator) {
                        collaboratorMembershipListeners.remove(eventId)?.remove()
                    }
                }

                val visibleEntries = joinedEntries.filter { entry ->
                    (entry.getString("eventId") ?: entry.id) !in missingEventIds
                }
                publishJoinedEntries(visibleEntries)
            }
    }

    private fun handleRemovedAttendee(eventId: String) {
        val entry = joinedEntries.firstOrNull { (it.getString("eventId") ?: it.id) == eventId } ?: return
        if (entry.getBoolean("isCollaborator") == true) {
            entry.reference.update("isAttendee", false)
            _joined.value = _joined.value.filterNot { it.eventId == eventId }
            SessionState.setJoined(_joined.value)
        } else {
            entry.reference.delete()
            joinedEntries = joinedEntries.filterNot { (it.getString("eventId") ?: it.id) == eventId }
            publishJoinedEntries(joinedEntries.filter {
                (it.getString("eventId") ?: it.id) !in missingEventIds
            })
        }
    }

    private fun handleRemovedCollaborator(eventId: String) {
        val entry = joinedEntries.firstOrNull {
            (it.getString("eventId") ?: it.id) == eventId && it.getBoolean("isCollaborator") == true
        } ?: return
        collaboratorMembershipListeners.remove(eventId)?.remove()
        if (entry.getBoolean("isAttendee") == true) {
            entry.reference.update("isCollaborator", false)
            _collaborated.value = _collaborated.value.filterNot { it.id == eventId }
        } else {
            entry.reference.delete()
            joinedEntries = joinedEntries.filterNot { (it.getString("eventId") ?: it.id) == eventId }
            publishJoinedEntries(joinedEntries.filter {
                (it.getString("eventId") ?: it.id) !in missingEventIds
            })
        }
        SessionState.reportManagedEventRemoved(eventId)
    }

    private fun removeUnavailableJoinedEvent(eventId: String) {
        missingEventIds.add(eventId)
        joinedEntries.filter { (it.getString("eventId") ?: it.id) == eventId }
            .forEach { it.reference.delete() }
        SessionState.reportManagedEventRemoved(eventId)
        val visibleEntries = joinedEntries.filter { entry ->
            (entry.getString("eventId") ?: entry.id) !in missingEventIds
        }
        publishJoinedEntries(visibleEntries)
    }

    private fun publishJoinedEntries(entries: List<com.google.firebase.firestore.DocumentSnapshot>) {
        val nextCollaborated = entries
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
        val removedCollaboratorIds = _collaborated.value.mapTo(mutableSetOf()) { it.id } -
            nextCollaborated.mapTo(mutableSetOf()) { it.id }
        removedCollaboratorIds.forEach(SessionState::reportManagedEventRemoved)
        _collaborated.value = nextCollaborated
        _joined.value = entries
            .filter { entry ->
                entry.getBoolean("isAttendee") == true ||
                    (entry.getBoolean("isAttendee") == null && entry.getBoolean("isCollaborator") != true)
            }
            .map { d ->
                JoinedEvent(
                    eventId = d.getString("eventId") ?: d.id,
                    name = d.getString("name").orEmpty(),
                    venue = d.getString("venue").orEmpty(),
                    dateMillis = d.getTimestamp("date")?.toDate()?.time
                )
            }
            .sortedBy { it.dateMillis ?: Long.MAX_VALUE }
        SessionState.setJoined(_joined.value)
    }

    fun refreshOwnedEvent(eventId: String) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("events").document(eventId).get(Source.SERVER)
            .addOnSuccessListener { snapshot ->
                val event = snapshot.toObject(EventInfo::class.java)?.copy(id = snapshot.id)
                if (event?.organizerId == uid) {
                    _owned.value = (_owned.value.filterNot { it.id == eventId } + event)
                        .sortedBy { it.date?.toDate()?.time ?: Long.MAX_VALUE }
                } else {
                    removeOwnedEvent(eventId)
                }
            }
            .addOnFailureListener { error ->
                if (error is com.google.firebase.firestore.FirebaseFirestoreException &&
                    error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
                ) {
                    removeOwnedEvent(eventId)
                }
            }
    }

    fun refreshOwnedEvents() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("events").whereEqualTo("organizerId", uid).get(Source.SERVER)
            .addOnSuccessListener { snapshot ->
                val refreshed = snapshot.toObjects(EventInfo::class.java)
                    .sortedBy { it.date?.toDate()?.time ?: Long.MAX_VALUE }
                _owned.value = refreshed
                clearManagedEventIfUnavailable(refreshed.mapTo(mutableSetOf()) { it.id })
            }
            .addOnFailureListener {
                // If the collection query is denied by Firestore rules, validate each visible card
                // individually so stale/deleted events still disappear from the picker.
                _owned.value.toList().forEach { event -> refreshOwnedEvent(event.id) }
            }
    }

    private fun removeOwnedEvent(eventId: String) {
        val updated = _owned.value.filterNot { it.id == eventId }
        _owned.value = updated
        clearManagedEventIfUnavailable(updated.mapTo(mutableSetOf()) { it.id })
    }

    private fun clearManagedEventIfUnavailable(ownedIds: Set<String>) {
        val managedId = SessionState.managedEventId.value
        if (managedId != null && managedId !in ownedIds && _collaborated.value.none { it.id == managedId }) {
            SessionState.manageEvent(null)
        }
    }

    fun validateEventForManagement(eventId: String, onResult: (Boolean) -> Unit) {
        val uid = auth.currentUser?.uid ?: return onResult(false)
        db.collection("events").document(eventId).get(Source.SERVER)
            .addOnSuccessListener { snapshot ->
                val event = snapshot.toObject(EventInfo::class.java)?.copy(id = snapshot.id)
                when {
                    event?.organizerId == uid -> {
                        _owned.value = (_owned.value.filterNot { it.id == eventId } + event)
                            .sortedBy { it.date?.toDate()?.time ?: Long.MAX_VALUE }
                        onResult(true)
                    }
                    event != null && _collaborated.value.any { it.id == eventId } -> onResult(true)
                    else -> {
                        removeEventFromLists(eventId)
                        onResult(false)
                    }
                }
            }
            .addOnFailureListener { onResult(false) }
    }

    private fun removeEventFromLists(eventId: String) {
        _owned.value = _owned.value.filterNot { it.id == eventId }
        _collaborated.value = _collaborated.value.filterNot { it.id == eventId }
        joinedEntries.filter { (it.getString("eventId") ?: it.id) == eventId }
            .forEach { it.reference.delete() }
        joinedEntries = joinedEntries.filterNot { (it.getString("eventId") ?: it.id) == eventId }
        publishJoinedEntries(joinedEntries.filter {
            (it.getString("eventId") ?: it.id) !in missingEventIds
        })
        if (SessionState.managedEventId.value == eventId) SessionState.manageEvent(null)
    }

    fun leaveJoinedEvent(eventId: String, onResult: (String?) -> Unit) {
        val uid = auth.currentUser?.uid ?: return onResult("Sign in to leave this event.")
        val eventRef = db.collection("events").document(eventId)
        val memberRef = eventRef.collection("members").document(uid)
        val joinedRef = db.collection("users").document(uid).collection("joinedEvents").document(eventId)
        joinedRef.get(Source.SERVER)
            .addOnSuccessListener { entry ->
                val batch = db.batch()
                batch.delete(memberRef)
                if (entry.getBoolean("isCollaborator") == true) {
                    batch.update(joinedRef, "isAttendee", false)
                } else {
                    batch.delete(joinedRef)
                }
                batch.commit()
                    .addOnSuccessListener { onResult(null) }
                    .addOnFailureListener { onResult(it.localizedMessage ?: "Couldn't leave this event.") }
            }
            .addOnFailureListener { onResult(it.localizedMessage ?: "Couldn't check your event membership.") }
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
        joinedEventListeners.values.forEach { it.remove() }
        joinedEventListeners.clear()
        attendeeMembershipListeners.values.forEach { it.remove() }
        attendeeMembershipListeners.clear()
        collaboratorMembershipListeners.values.forEach { it.remove() }
        collaboratorMembershipListeners.clear()
        missingEventIds.clear()
        joinedEntries = emptyList()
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