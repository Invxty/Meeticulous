package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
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

                        // 3. Now we can read the event, so save it to our own list
                        db.collection("events").document(eventId).get()
                            .addOnSuccessListener { ev ->
                                val entry = hashMapOf<String, Any?>(
                                    "name" to ev.getString("name").orEmpty(),
                                    "venue" to ev.getString("venue").orEmpty(),
                                    "date" to ev.getTimestamp("date"),
                                    "joinedAt" to FieldValue.serverTimestamp()
                                )
                                db.collection("users").document(uid)
                                    .collection("joinedEvents").document(eventId).set(entry)
                                    .addOnSuccessListener {
                                        _loading.value = false
                                        onJoined(eventId)
                                    }
                                    .addOnFailureListener { fail("Joined, but couldn't save it to your list. Enter the code again.") }
                            }
                            .addOnFailureListener { fail("Joined, but couldn't load the event. Enter the code again.") }
                    }
                    .addOnFailureListener { fail("Couldn't join this event. Check your connection and try again.") }
            }
            .addOnFailureListener { fail("Couldn't check that code. Check your connection and try again.") }
    }
}