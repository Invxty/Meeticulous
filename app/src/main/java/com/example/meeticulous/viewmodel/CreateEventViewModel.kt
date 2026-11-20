package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Date

/** Holds the saving/error state and writes the new event document. */
class CreateEventViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun clearError() { _error.value = null }

    fun create(
        name: String,
        venue: String,
        description: String,
        dateMillis: Long?,
        onCreated: (String) -> Unit
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        when {
            uid == null -> { _error.value = "You need to be signed in to create an event."; return }
            name.isBlank() -> { _error.value = "Give your event a name."; return }
            dateMillis == null -> { _error.value = "Pick the event date."; return }
        }

        _saving.value = true
        _error.value = null

        val doc = db.collection("events").document() // id is generated here
        val data = hashMapOf(
            "name" to name.trim(),
            "venue" to venue.trim(),
            "description" to description.trim(),
            "date" to Timestamp(Date(dateMillis!!)),
            "organizerId" to uid          // the security rules check this field
        )
        doc.set(data)
            .addOnSuccessListener {
                _saving.value = false
                onCreated(doc.id)
            }
            .addOnFailureListener { e ->
                _saving.value = false
                _error.value = e.localizedMessage ?: "Could not create the event."
            }
    }
}