package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Redeems an admin code (adminCodes/<code> = { eventId, organizerId }) and registers the person as an
 * organizer at events/<eventId>/admins/<uid>. Call [join] from wherever organizers enter a code.
 */
class AdminJoinViewModel : ViewModel() {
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
        val user = auth.currentUser ?: return fail("Sign in first.")
        val uid = user.uid
        val code = rawCode.trim().uppercase()
        if (code.length != 6) return fail("Enter the 6-character admin code.")

        _loading.value = true
        _error.value = null

        db.collection("adminCodes").document(code).get()
            .addOnSuccessListener { codeSnap ->
                val eventId = codeSnap.getString("eventId")
                if (!codeSnap.exists() || eventId == null) {
                    return@addOnSuccessListener fail("That admin code wasn't found. It may have been replaced.")
                }
                if (codeSnap.getString("organizerId") == uid) {
                    return@addOnSuccessListener fail("You created this event, so you're already its organizer.")
                }

                // Use the profile name so the creator sees who joined; fall back to the auth account.
                db.collection("profiles").document(uid).get().addOnCompleteListener { task ->
                    val p = if (task.isSuccessful) task.result else null
                    val fromProfile = listOf(p?.getString("firstName"), p?.getString("lastName"))
                        .filterNotNull().joinToString(" ").trim()
                    val name = fromProfile
                        .ifBlank { p?.getString("name").orEmpty().trim() }
                        .ifBlank { user.displayName.orEmpty().trim() }
                        .ifBlank { user.email.orEmpty().substringBefore("@") }
                        .ifBlank { "Organizer" }

                    db.collection("events").document(eventId).collection("admins").document(uid)
                        .set(mapOf("name" to name, "code" to code, "joinedAt" to FieldValue.serverTimestamp()))
                        .addOnSuccessListener {
                            val listEntry = mapOf(
                                "name" to codeSnap.getString("eventName").orEmpty().ifBlank { "Collaborator event" },
                                "venue" to codeSnap.getString("eventVenue").orEmpty(),
                                "date" to codeSnap.getTimestamp("eventDate"),
                                "joinedAt" to FieldValue.serverTimestamp(),
                                "eventId" to eventId,
                                "isCollaborator" to true
                            )
                            val joinedEventRef = db.collection("users").document(uid)
                                .collection("joinedEvents").document(eventId)
                            joinedEventRef.get()
                                .addOnSuccessListener { existingEntry ->
                                    val alreadyAttending = existingEntry.getBoolean("isAttendee")
                                        ?: (existingEntry.exists() && existingEntry.getBoolean("isCollaborator") != true)
                                    val entry = listEntry + mapOf(
                                        "eventId" to eventId,
                                        "isCollaborator" to true,
                                        "isAttendee" to alreadyAttending
                                    )
                                    joinedEventRef.set(entry, SetOptions.merge())
                                        .addOnSuccessListener {
                                            _loading.value = false
                                            onJoined(eventId)
                                        }
                                        .addOnFailureListener {
                                            fail("Joined, but couldn't save the event to your collaborator list. Check your connection and try again.")
                                        }
                                }
                                .addOnFailureListener {
                                    fail("Joined, but couldn't check your event list. Check your connection and try again.")
                                }
                        }
                        .addOnFailureListener { fail("Couldn't join as an organizer. Check your connection and try again.") }
                }
            }
            .addOnFailureListener { fail("Couldn't check that code. Check your connection and try again.") }
    }
}