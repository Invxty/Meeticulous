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
import kotlinx.coroutines.launch

class ProgramViewModel : ViewModel() {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // ── Official program (read-only), merged from ALL shown events ───────
    /** Each activity paired with its document id; every activity carries its own eventId. */
    private val _activities = MutableStateFlow<List<Pair<String, EventActivity>>>(emptyList())
    val activities: StateFlow<List<Pair<String, EventActivity>>> = _activities

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // One listener per event (plain whereEqualTo, which the security rules accept).
    private val activityListeners = mutableListOf<ListenerRegistration>()
    private val activitiesByEvent = mutableMapOf<String, List<Pair<String, EventActivity>>>()
    private val errors = mutableMapOf<String, String>()
    private val loaded = mutableSetOf<String>()

    // ── Personal schedule (My Program) ── unchanged ──────────────────────
    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedIds: StateFlow<Set<String>> = _selectedIds.asStateFlow()

    private val listenerError = MutableStateFlow<String?>(null)
    private val writeError = MutableStateFlow<String?>(null)

    val syncError: StateFlow<String?> =
        combine(listenerError, writeError) { l, w -> l ?: w }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var myProgramListener: ListenerRegistration? = null

    private fun myProgramCollection(): CollectionReference? =
        auth.currentUser?.uid?.let { db.collection("users").document(it).collection("myProgram") }

    init {
        // Rebuild the listeners whenever the set of shown events changes.
        viewModelScope.launch { SessionState.targetEventIds.collect { attachActivities(it) } }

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

    private fun attachActivities(ids: List<String>) {
        activityListeners.forEach { it.remove() }
        activityListeners.clear()
        activitiesByEvent.clear(); errors.clear(); loaded.clear()
        _activities.value = emptyList()
        _error.value = null
        _isLoading.value = ids.isNotEmpty()

        ids.forEach { id ->
            activityListeners += db.collection("activities")
                .whereEqualTo("eventId", id)
                .addSnapshotListener { snapshot, e ->
                    loaded += id
                    _isLoading.value = loaded.size < ids.size // loading until every event answered
                    if (e != null) {
                        errors[id] = e.localizedMessage ?: "Could not load the program."
                    } else {
                        errors.remove(id)
                        activitiesByEvent[id] = snapshot?.documents?.mapNotNull { doc ->
                            doc.toObject(EventActivity::class.java)?.let { doc.id to it }
                        } ?: emptyList()
                    }
                    _error.value = errors.values.firstOrNull()
                    // Merge every event's activities, sorted by start time.
                    _activities.value = activitiesByEvent.values.flatten()
                        .sortedBy { it.second.startTime?.toDate()?.time ?: Long.MAX_VALUE }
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
        activityListeners.forEach { it.remove() }
        myProgramListener?.remove()
        super.onCleared()
    }
}