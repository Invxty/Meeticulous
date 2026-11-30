package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.example.meeticulous.data.EventActivity
import com.example.meeticulous.data.EventAnnouncement
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.example.meeticulous.push.PushSender

/** An announcement this organizer posted, with the event it belongs to. */
data class SentAnnouncement(val eventId: String, val announcement: EventAnnouncement)

/**
 * Posts an announcement to the `announcements` collection, which is what AlertsViewModel reads:
 * { eventId, title, message, timestamp }. Everyone who joined the event sees it in their alerts.
 * Also lists the activities of the chosen event for the optional "program" picker, and the
 * announcements already sent for the events the organizer owns.
 */
class OrganizerAnnouncementViewModel : ViewModel() {
    companion object {
        const val MAX_MESSAGE = 500

        /** The bold heading attendees see: the event, plus the program item when one is chosen. */
        fun titleFor(eventName: String, activity: EventActivity?): String {
            val event = eventName.ifBlank { "Event" }
            return if (activity != null && activity.title.isNotBlank()) "$event · ${activity.title}" else event
        }
    }

    private val db = FirebaseFirestore.getInstance()
    private var listener: ListenerRegistration? = null
    private var attachedId: String? = null

    private val _activities = MutableStateFlow<List<EventActivity>>(emptyList())
    val activities: StateFlow<List<EventActivity>> = _activities.asStateFlow()

    private val sentListeners = mutableListOf<ListenerRegistration>()
    private val sentByEvent = mutableMapOf<String, List<SentAnnouncement>>()
    private var sentIds: List<String> = emptyList()

    private val _sent = MutableStateFlow<List<SentAnnouncement>>(emptyList())
    /** Newest first. One that is still being saved has no timestamp yet and sits at the top. */
    val sent: StateFlow<List<SentAnnouncement>> = _sent.asStateFlow()

    private val _sentError = MutableStateFlow<String?>(null)
    val sentError: StateFlow<String?> = _sentError.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** Call whenever the list of owned event ids changes. Does nothing if the ids are the same. */
    fun attachSent(ids: List<String>) {
        if (ids == sentIds) return
        sentIds = ids
        sentListeners.forEach { it.remove() }
        sentListeners.clear()
        sentByEvent.clear()
        _sent.value = emptyList()
        _sentError.value = null
        ids.forEach { id ->
            sentListeners += db.collection("announcements")
                .whereEqualTo("eventId", id)
                .addSnapshotListener { snap, e ->
                    if (e != null) {
                        _sentError.value = e.localizedMessage ?: "Could not load your announcements."
                        return@addSnapshotListener
                    }
                    _sentError.value = null
                    sentByEvent[id] = snap?.toObjects(EventAnnouncement::class.java).orEmpty()
                        .map { SentAnnouncement(id, it) }
                    _sent.value = sentByEvent.values.flatten()
                        .sortedByDescending { it.announcement.timestamp?.toDate()?.time ?: Long.MAX_VALUE }
                }
        }
    }

    /** Call with the chosen event id, or null when none is chosen. */
    fun attach(eventId: String?) {
        if (eventId == attachedId) return
        attachedId = eventId
        listener?.remove()
        listener = null
        _activities.value = emptyList()
        if (eventId == null) return
        listener = db.collection("activities")
            .whereEqualTo("eventId", eventId)
            .addSnapshotListener { snap, e ->
                if (e != null) return@addSnapshotListener
                _activities.value = snap?.documents.orEmpty()
                    .mapNotNull { it.toObject(EventActivity::class.java) }
                    .sortedWith(compareBy({ it.startTime?.toDate()?.time ?: Long.MAX_VALUE }, { it.title.lowercase() }))
            }
    }

    /** [onResult] gets null on success, otherwise a message for the organizer. */
    fun post(eventId: String, eventName: String, activity: EventActivity?, message: String, onResult: (String?) -> Unit) {
        if (_busy.value) return
        val text = message.trim()
        if (eventId.isBlank()) return onResult("Choose an event first.")
        if (text.isEmpty()) return onResult("Write a message first.")
        if (text.length > MAX_MESSAGE) return onResult("Keep the message under $MAX_MESSAGE characters.")

        val fields = mutableMapOf(
            "eventId" to eventId,
            "title" to titleFor(eventName, activity),
            "message" to text,
            "timestamp" to FieldValue.serverTimestamp()
        )
        if (activity != null) fields["activityId"] = activity.id // optional reference to the program item

        _busy.value = true
        db.collection("announcements").add(fields)
            .addOnSuccessListener {  doc -> PushSender.send(doc.id); _busy.value = false; onResult(null) }
            .addOnFailureListener { _busy.value = false; onResult(it.localizedMessage ?: "Couldn't send the announcement.") }
    }

    /**
     * Deletes announcements by document id. This removes them for every attendee as well.
     * [onResult] gets null on success, otherwise a message for the organizer.
     */
    fun deleteSent(ids: List<String>, onResult: (String?) -> Unit) {
        if (_busy.value || ids.isEmpty()) return
        _busy.value = true
        val chunks = ids.chunked(400) // Firestore batches hold up to 500 writes
        fun run(i: Int) {
            if (i >= chunks.size) {
                _busy.value = false
                onResult(null)
                return
            }
            val batch = db.batch()
            chunks[i].forEach { batch.delete(db.collection("announcements").document(it)) }
            batch.commit()
                .addOnSuccessListener { run(i + 1) }
                .addOnFailureListener {
                    _busy.value = false
                    onResult(it.localizedMessage ?: "Couldn't delete the announcements.")
                }
        }
        run(0)
    }

    override fun onCleared() {
        sentListeners.forEach { it.remove() }
        listener?.remove()
        super.onCleared()
    }
}