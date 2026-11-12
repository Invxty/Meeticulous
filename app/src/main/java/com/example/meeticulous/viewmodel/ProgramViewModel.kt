package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.meeticulous.data.EventActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class ProgramViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // ── Official program (read-only) ─────────────────────────────────────
    /** Each activity paired with its Firestore document id. */
    private val _activities = MutableStateFlow<List<Pair<String, EventActivity>>>(emptyList())
    val activities: StateFlow<List<Pair<String, EventActivity>>> = _activities

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var listener: ListenerRegistration? = null

    // ── Personal schedule (My Program) ───────────────────────────────────
    // Stored at users/{uid}/myProgram/{activityId}. Only ids are stored, so the official
    // program is never touched. Firestore applies local writes immediately (even offline),
    // so the UI updates instantly and a rejected write rolls itself back.
    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedIds: StateFlow<Set<String>> = _selectedIds.asStateFlow()

    private val listenerError = MutableStateFlow<String?>(null)
    private val writeError = MutableStateFlow<String?>(null)

    /** Non-null when My Program failed to load or a change was rejected. */
    val syncError: StateFlow<String?> =
        combine(listenerError, writeError) { l, w -> l ?: w }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var myProgramListener: ListenerRegistration? = null

    private fun myProgramCollection(): CollectionReference? =
        auth.currentUser?.uid?.let { db.collection("users").document(it).collection("myProgram") }

    init {
        listener = db.collection("activities")
            .orderBy("startTime")
            .addSnapshotListener { snapshot, e ->
                _isLoading.value = false
                if (e != null) {
                    _error.value = e.localizedMessage
                    return@addSnapshotListener
                }
                _error.value = null
                _activities.value = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(EventActivity::class.java)?.let { doc.id to it }
                } ?: emptyList()
            }

        val mine = myProgramCollection()
        if (mine == null) {
            listenerError.value = "Sign in to save activities to My Program."
        } else {
            myProgramListener = mine.addSnapshotListener { snap, e ->
                if (e != null) {
                    listenerError.value = "My Program could not be synced."
                    return@addSnapshotListener
                }
                listenerError.value = null
                _selectedIds.value = snap?.documents?.map { it.id }?.toSet() ?: emptySet()
            }
        }
    }

    fun addToMyProgram(activityId: String) {
        if (activityId in _selectedIds.value) return // prevents duplicates
        myProgramCollection()?.document(activityId)
            ?.set(mapOf("addedAt" to FieldValue.serverTimestamp()))
            ?.addOnSuccessListener { writeError.value = null }
            ?.addOnFailureListener { writeError.value = "That change was not saved. Try again." }
    }

    fun removeFromMyProgram(activityId: String) {
        myProgramCollection()?.document(activityId)
            ?.delete()
            ?.addOnSuccessListener { writeError.value = null }
            ?.addOnFailureListener { writeError.value = "That change was not saved. Try again." }
    }

    override fun onCleared() {
        listener?.remove()
        myProgramListener?.remove()
        super.onCleared()
    }
}