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
import java.security.SecureRandom


internal object CodeGen {
    // No 0/O or 1/I, so codes are easy to read aloud and type
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()
    fun next(length: Int = 6): String =
        (1..length).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")
}

class EventCodeViewModel : ViewModel() {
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
        // Follows the managed event, not the one the attendee is viewing.
        viewModelScope.launch { SessionState.managedEventId.collect { attach(it) } }
    }

    private fun attach(eventId: String?) {
        listener?.remove()
        listener = null
        _code.value = null
        _error.value = null
        if (eventId == null) return
        listener = db.collection("events").document(eventId)
            .addSnapshotListener { snap, e ->
                if (e != null) {
                    _error.value = e.localizedMessage
                    return@addSnapshotListener
                }
                _code.value = snap?.getString("joinCode")?.takeIf { it.isNotBlank() }
            }
    }

    /** Creates a new code. Any previous code stops working for new attendees. */
    fun generate() {
        val eventId = SessionState.managedEventId.value ?: return
        val uid = auth.currentUser?.uid ?: return
        if (_busy.value) return
        _busy.value = true
        _error.value = null

        db.collection("events").document(eventId).get()
            .addOnSuccessListener { event ->
                if (!event.exists()) {
                    _error.value = "Couldn't find this event."
                    _busy.value = false
                    return@addOnSuccessListener
                }
                val eventDetails = mapOf(
                    "eventName" to event.getString("name").orEmpty(),
                    "eventVenue" to event.getString("venue").orEmpty(),
                    "eventDate" to event.getTimestamp("date")
                )
                tryCreate(eventId, uid, _code.value, 0, eventDetails)
            }
            .addOnFailureListener {
                _error.value = "Couldn't load this event to create a join code."
                _busy.value = false
            }
    }

    private fun tryCreate(
        eventId: String,
        uid: String,
        oldCode: String?,
        attempt: Int,
        eventDetails: Map<String, Any?>
    ) {
        val code = CodeGen.next()
        db.collection("eventCodes").document(code)
            .set(eventDetails + mapOf("eventId" to eventId, "organizerId" to uid))
            .addOnSuccessListener {
                db.collection("events").document(eventId).update("joinCode", code)
                    .addOnSuccessListener {
                        oldCode?.let { db.collection("eventCodes").document(it).delete() }
                        _busy.value = false
                    }
                    .addOnFailureListener {
                        _error.value = "The code was created but couldn't be saved to the event."
                        _busy.value = false
                    }
            }
            .addOnFailureListener {
                // A collision with an existing code is denied by the rules, so try another.
                if (attempt < 3) {
                    tryCreate(eventId, uid, oldCode, attempt + 1, eventDetails)
                } else {
                    _error.value = "Couldn't create a code. Check that this event's organizerId is your UID."
                    _busy.value = false
                }
            }
    }

    override fun onCleared() {
        listener?.remove()
        super.onCleared()
    }
}