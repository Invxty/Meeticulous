package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class JoinViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun clearError() { _error.value = null }

    private fun fail(message: String) {
        _error.value = message
        _loading.value = false
    }

    fun join(rawCode: String, onJoined: (String) -> Unit) {
        if (_loading.value) return
        val uid = auth.currentUser?.uid ?: return fail("Sign in first.")
        val code = rawCode.trim().uppercase()
        if (code.length != 6) return fail("Enter the 6-character code from your organizer.")

        _loading.value = true
        _error.value = null

        // 1. Look up the code
        db.collection("eventCodes").document(code).get()
            .addOnSuccessListener { codeSnap ->
                val eventId = codeSnap.getString("eventId")
                if (!codeSnap.exists() || eventId == null) {
                    return@addOnSuccessListener fail("That code wasn't found. Check it and try again.")
                }

                // 2. Become a member (the rules verify the code belongs to this event)
                db.collection("events").document(eventId).collection("members").document(uid)
                    .set(mapOf("code" to code, "joinedAt" to FieldValue.serverTimestamp()))
                    .addOnSuccessListener {
                        // The event code carries display details, so joining doesn't need an event read.
                        val entry = hashMapOf(
                            "name" to codeSnap.getString("eventName").orEmpty().ifBlank { "Event" },
                            "venue" to codeSnap.getString("eventVenue").orEmpty(),
                            "date" to codeSnap.getTimestamp("eventDate"),
                            "joinedAt" to FieldValue.serverTimestamp(),
                            "eventId" to eventId,
                            "isAttendee" to true
                        )
                        db.collection("users").document(uid)
                            .collection("joinedEvents").document(eventId)
                            .set(entry, SetOptions.merge())
                            .addOnSuccessListener {
                                _loading.value = false
                                onJoined(eventId)
                            }
                            .addOnFailureListener {
                                fail("Joined, but couldn't save it to your list. Check your connection and try again.")
                            }
                    }
                    .addOnFailureListener { fail("Couldn't join this event. Check your connection and try again.") }
            }
            .addOnFailureListener { fail("Couldn't check that code. Check your connection and try again.") }
    }
}