package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.example.meeticulous.data.EventActivity
import com.example.meeticulous.data.EventInfo
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/** What the editor collects. Times are epoch millis in the device time zone. */
data class ActivityDraft(
    val title: String = "",
    val description: String = "",
    val venue: String = "",
    val speaker: String = "",
    val startMillis: Long? = null,
    val endMillis: Long? = null
)

/** Scheduling rules. Used by the editor for live messages and again by [EventProgramViewModel.save]. */
object ScheduleRules {
    /**
     * Returns a message when the schedule is not allowed, or null when it is fine.
     * [original] is the saved (start, end) of the activity being edited, null for a new one.
     * An edit that leaves the schedule untouched is always allowed, so a past activity can still
     * have its title fixed. Any changed schedule must be on today or later and not already over.
     */
    fun validate(
        startMillis: Long?,
        endMillis: Long?,
        original: Pair<Long?, Long?>?,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
        eventDate: LocalDate? = null,
        eventStartMillis: Long? = null,
        eventEndMillis: Long? = null
    ): String? {
        if (startMillis == null) return "Choose a start date and time."
        if (endMillis == null) return "Choose an end date and time."
        if (endMillis <= startMillis) return "The end time must be later than the start time."
        if (original != null && original.first == startMillis && original.second == endMillis) return null
        val startDate = Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDate()
        val endDate = Instant.ofEpochMilli(endMillis).atZone(zone).toLocalDate()
        if (eventDate != null && (startDate != eventDate || endDate != eventDate)) {
            return "Activities must be scheduled on the event date."
        }
        if (eventStartMillis != null && startMillis < eventStartMillis) {
            return "An activity can't start before the event starts."
        }
        if (eventEndMillis != null && endMillis > eventEndMillis) {
            return "An activity can't finish after the event ends."
        }
        if (startDate.isBefore(LocalDate.now(zone))) return "Past dates can't be used. Choose today or a later date."
        if (startMillis < nowMillis) return "That start time has already passed. Choose a later time."
        return null
    }
}

/** Reads, adds, edits and deletes the activities (program) of ONE event in the `activities` collection. */
class EventProgramViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()
    private var listener: ListenerRegistration? = null
    private var attachedId: String? = null

    private val _activities = MutableStateFlow<List<EventActivity>>(emptyList())
    /** Chronological: earliest start first, activities without a start time last. */
    val activities: StateFlow<List<EventActivity>> = _activities.asStateFlow()

    private val _eventDate = MutableStateFlow<LocalDate?>(null)
    val eventDate: StateFlow<LocalDate?> = _eventDate.asStateFlow()
    private val _eventInfo = MutableStateFlow<EventInfo?>(null)
    val eventInfo: StateFlow<EventInfo?> = _eventInfo.asStateFlow()
    private var eventListener: ListenerRegistration? = null

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun attach(eventId: String) {
        if (eventId == attachedId) return
        attachedId = eventId
        listener?.remove()
        eventListener?.remove()
        _activities.value = emptyList()
        _eventDate.value = null
        _eventInfo.value = null
        _error.value = null
        eventListener = db.collection("events").document(eventId)
            .addSnapshotListener { snap, e ->
                if (e != null) {
                    _error.value = e.localizedMessage ?: "Could not load the event date."
                    return@addSnapshotListener
                }
                val event = snap?.toObject(EventInfo::class.java)?.copy(id = eventId)
                _eventInfo.value = event
                _eventDate.value = event?.date?.toDate()?.toInstant()
                    ?.atZone(ZoneId.systemDefault())?.toLocalDate()
            }
        listener = db.collection("activities")
            .whereEqualTo("eventId", eventId)
            .addSnapshotListener { snap, e ->
                if (e != null) {
                    _error.value = e.localizedMessage ?: "Could not load the program."
                    return@addSnapshotListener
                }
                _error.value = null
                _activities.value = snap?.documents.orEmpty()
                    .mapNotNull { it.toObject(EventActivity::class.java) }
                    .sortedWith(compareBy({ it.startTime?.toDate()?.time ?: Long.MAX_VALUE }, { it.title.lowercase() }))
            }
    }

    /**
     * Adds ([existing] == null) or updates an activity of [eventId].
     * [onResult] gets null on success, otherwise a message that can be shown to the admin.
     */
    fun save(eventId: String, existing: EventActivity?, draft: ActivityDraft, onResult: (String?) -> Unit) {
        if (_busy.value) return
        if (draft.title.isBlank()) return onResult("Add a title for this activity.")
        val original = existing?.let { it.startTime?.toDate()?.time to it.endTime?.toDate()?.time }
        val eventDay = _eventDate.value
            ?: return onResult("Wait for the event date to load, then try again.")
        val eventStart = _eventInfo.value?.startTime?.toDate()?.time
        val eventEnd = _eventInfo.value?.endTime?.toDate()?.time
        ScheduleRules.validate(
            draft.startMillis,
            draft.endMillis,
            original,
            eventDate = eventDay,
            eventStartMillis = eventStart,
            eventEndMillis = eventEnd
        )?.let { return onResult(it) }

        val fields = mutableMapOf(
            "title" to draft.title.trim(),
            "description" to draft.description.trim(),
            "venue" to draft.venue.trim(),
            "speaker" to draft.speaker.trim(),
            "startTime" to Timestamp(Date(draft.startMillis!!)),
            "endTime" to Timestamp(Date(draft.endMillis!!)),
            "lastUpdated" to FieldValue.serverTimestamp()
        )
        _busy.value = true
        val succeed = { _busy.value = false; onResult(null) }
        val fail = { e: Exception -> _busy.value = false; onResult(e.localizedMessage ?: "Couldn't save the activity.") }
        if (existing == null) {
            fields["eventId"] = eventId
            db.collection("activities").add(fields)
                .addOnSuccessListener { succeed() }
                .addOnFailureListener { fail(it) }
        } else {
            db.collection("activities").document(existing.id).update(fields)
                .addOnSuccessListener { succeed() }
                .addOnFailureListener { fail(it) }
        }
    }

    /** Deletes an event and its event-scoped data. The creator check is enforced by Firestore too. */
    fun deleteEvent(eventId: String, onResult: (String?) -> Unit) {
        if (_busy.value) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: return onResult("Sign in to delete this event.")
        _busy.value = true
        _error.value = null
        val eventRef = db.collection("events").document(eventId)
        eventRef.get()
            .addOnSuccessListener { event ->
                if (!event.exists() || event.getString("organizerId") != uid) {
                    _busy.value = false
                    onResult("Only the event creator can delete this event.")
                    return@addOnSuccessListener
                }

                val reads = listOf(
                    db.collection("activities").whereEqualTo("eventId", eventId).get(),
                    db.collection("announcements").whereEqualTo("eventId", eventId).get(),
                    eventRef.collection("members").get(),
                    eventRef.collection("admins").get(),
                    db.collection("adminCodes")
                        .whereEqualTo("eventId", eventId)
                        .get()
                )
                Tasks.whenAllSuccess<Any>(reads)
                    .addOnSuccessListener { snapshots ->
                        val activities = (snapshots[0] as QuerySnapshot).documents
                        val announcements = (snapshots[1] as QuerySnapshot).documents
                        val members = (snapshots[2] as QuerySnapshot).documents
                        val admins = (snapshots[3] as QuerySnapshot).documents
                        val adminCodes = (snapshots[4] as QuerySnapshot).documents
                        val participantIds = (members.map { it.id } + admins.map { it.id }).distinct()
                        val joinedReads = participantIds.map { participantId ->
                            db.collection("users").document(participantId)
                                .collection("joinedEvents").document(eventId).get()
                        }

                        val afterJoinedReads: (List<com.google.firebase.firestore.DocumentSnapshot>) -> Unit = { joinedSnapshots ->
                            val joinedRefs = joinedSnapshots.filter { it.exists() }.map { it.reference }
                            commitDeleteBatches(joinedRefs, 0) { joinedError ->
                                if (joinedError != null) {
                                    _busy.value = false
                                    onResult(joinedError)
                                } else {
                                    val refs = buildList {
                                        activities.forEach { add(it.reference) }
                                        announcements.forEach { add(it.reference) }
                                        members.forEach { add(it.reference) }
                                        admins.forEach { add(it.reference) }
                                        adminCodes.forEach { add(it.reference) }
                                        event.getString("joinCode")?.takeIf { it.isNotBlank() }?.let {
                                            add(db.collection("eventCodes").document(it))
                                        }
                                        add(eventRef)
                                    }.distinctBy(DocumentReference::getPath)
                                    commitDeleteBatches(refs, 0) { deleteError ->
                                        _busy.value = false
                                        if (deleteError == null) {
                                            listener?.remove()
                                            listener = null
                                            eventListener?.remove()
                                            eventListener = null
                                            attachedId = null
                                            _activities.value = emptyList()
                                            _eventDate.value = null
                                            _eventInfo.value = null
                                            _error.value = null
                                        }
                                        onResult(deleteError)
                                    }
                                }
                            }
                        }

                        if (joinedReads.isEmpty()) {
                            afterJoinedReads(emptyList())
                        } else {
                            Tasks.whenAllSuccess<com.google.firebase.firestore.DocumentSnapshot>(joinedReads)
                                .addOnSuccessListener(afterJoinedReads)
                                .addOnFailureListener {
                                    _busy.value = false
                                    onResult(it.localizedMessage ?: "Couldn't load event memberships.")
                                }
                        }
                    }
                    .addOnFailureListener {
                        _busy.value = false
                        onResult(it.localizedMessage ?: "Couldn't load the event data to delete it.")
                    }
            }
            .addOnFailureListener {
                _busy.value = false
                onResult(it.localizedMessage ?: "Couldn't verify the event creator.")
            }
    }

    private fun commitDeleteBatches(
        refs: List<DocumentReference>,
        startIndex: Int,
        onResult: (String?) -> Unit
    ) {
        if (startIndex >= refs.size) return onResult(null)
        val chunk = refs.drop(startIndex).take(400)
        val batch = db.batch()
        chunk.forEach(batch::delete)
        batch.commit()
            .addOnSuccessListener { commitDeleteBatches(refs, startIndex + chunk.size, onResult) }
            .addOnFailureListener { onResult(it.localizedMessage ?: "Couldn't remove all event data.") }
    }

    fun delete(activity: EventActivity, onResult: (String?) -> Unit) {
        if (_busy.value) return
        _busy.value = true
        db.collection("activities").document(activity.id).delete()
            .addOnSuccessListener { _busy.value = false; onResult(null) }
            .addOnFailureListener { _busy.value = false; onResult(it.localizedMessage ?: "Couldn't remove the activity.") }
    }

    /** Deletes several activities at once (Firestore batches of up to 400). */
    fun deleteMany(activities: List<EventActivity>, onResult: (String?) -> Unit) {
        if (_busy.value || activities.isEmpty()) return
        _busy.value = true
        val chunks = activities.map { it.id }.chunked(400)
        fun run(i: Int) {
            if (i >= chunks.size) {
                _busy.value = false
                onResult(null)
                return
            }
            val batch = db.batch()
            chunks[i].forEach { batch.delete(db.collection("activities").document(it)) }
            batch.commit()
                .addOnSuccessListener { run(i + 1) }
                .addOnFailureListener {
                    _busy.value = false
                    onResult(it.localizedMessage ?: "Couldn't remove the activities.")
                }
        }
        run(0)
    }

    override fun onCleared() {
        listener?.remove()
        eventListener?.remove()
        super.onCleared()
    }
}