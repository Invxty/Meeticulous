package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Admin event code. Generated the same way as the user code in [EventCodeViewModel]
 * (same CodeGen, same collision retry, regenerating replaces the old code), but:
 *  - it is stored only in adminCodes/<code> = { eventId, organizerId }, never on the events
 *    document, because attendees can read that document;
 *  - the current code is found by querying adminCodes for this event and this organizer.
 */
class AdminCodeViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val _code = MutableStateFlow<String?>(null)
    val code: StateFlow<String?> = _code.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var listener: ListenerRegistration? = null

    init {
        viewModelScope.launch { SessionState.managedEventId.collect { attach(it) } }
    }

    private fun attach(eventId: String?) {
        listener?.remove()
        listener = null
        _code.value = null
        _error.value = null
        val uid = auth.currentUser?.uid
        if (eventId == null || uid == null) return
        listener = db.collection("adminCodes")
            .whereEqualTo("eventId", eventId)
            .whereEqualTo("organizerId", uid)
            .addSnapshotListener { snap, e ->
                if (e != null) {
                    _error.value = e.localizedMessage
                    return@addSnapshotListener
                }
                val codeDocument = snap?.documents?.firstOrNull()
                _code.value = codeDocument?.id

                if (codeDocument != null && codeDocument.getString("eventName").isNullOrBlank()) {
                    db.collection("events").document(eventId).get()
                        .addOnSuccessListener { event ->
                            if (event.exists()) {
                                codeDocument.reference.update(
                                    mapOf(
                                        "eventName" to event.getString("name").orEmpty(),
                                        "eventVenue" to event.getString("venue").orEmpty(),
                                        "eventDate" to event.getTimestamp("date")
                                    )
                                )
                            }
                        }
                }
            }
    }

    /** Creates a new admin code. The previous one is deleted and stops working. */
    fun generate() {
        val eventId = SessionState.managedEventId.value ?: return
        val uid = auth.currentUser?.uid ?: return
        if (_busy.value) return
        _busy.value = true
        _error.value = null
        db.collection("events").document(eventId).get()
            .addOnSuccessListener { event ->
                if (!event.exists()) {
                    _error.value = "This event could not be found."
                    _busy.value = false
                    return@addOnSuccessListener
                }
                val eventDetails = mapOf(
                    "eventName" to event.getString("name").orEmpty(),
                    "eventVenue" to event.getString("venue").orEmpty(),
                    "eventDate" to event.getTimestamp("date")
                )
                tryCreate(eventId, uid, _code.value, eventDetails, 0)
            }
            .addOnFailureListener {
                _error.value = it.localizedMessage ?: "Couldn't load this event."
                _busy.value = false
            }
    }

    private fun tryCreate(
        eventId: String,
        uid: String,
        oldCode: String?,
        eventDetails: Map<String, Any?>,
        attempt: Int
    ) {
        val code = CodeGen.next()
        db.collection("adminCodes").document(code)
            .set(eventDetails + mapOf("eventId" to eventId, "organizerId" to uid))
            .addOnSuccessListener {
                oldCode?.let { db.collection("adminCodes").document(it).delete() }
                _busy.value = false
            }
            .addOnFailureListener {
                // A collision with an existing code is denied by the rules, so try another
                if (attempt < 3) {
                    tryCreate(eventId, uid, oldCode, eventDetails, attempt + 1)
                } else {
                    _error.value = "Couldn't create an admin code. Check that this event's organizerId is your UID."
                    _busy.value = false
                }
            }
    }

    override fun onCleared() {
        listener?.remove()
        super.onCleared()
    }
}