package com.example.meeticulous.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.meeticulous.push.ReminderItem
import com.example.meeticulous.push.ReminderScheduler
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

// Watches My Program and the activities of the joined events, and keeps the
// reminder alarms in step with them while the app is open.
class ReminderViewModel(app: Application) : AndroidViewModel(app) {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var selectedIds: Set<String>? = null          // null until My Program has loaded
    private var joinedIds: Set<String> = emptySet()
    private val activitiesByEvent = mutableMapOf<String, List<ReminderItem>>()
    private val activityListeners = mutableMapOf<String, ListenerRegistration>()
    private var myProgramListener: ListenerRegistration? = null

    // The activities the user added: users/{uid}/myProgram/{activityId}.
    fun start() {
        if (myProgramListener != null) return
        val uid = auth.currentUser?.uid ?: return
        myProgramListener = db.collection("users").document(uid).collection("myProgram")
            .addSnapshotListener { snap, e ->
                if (e != null || snap == null) return@addSnapshotListener
                selectedIds = snap.documents.map { it.id }.toSet()
                resync()
            }
    }

    // Call with the ids of the events the user joined, once that list has loaded.
    fun setJoinedEvents(ids: Set<String>) {
        joinedIds = ids

        // Stop listening to events the user is no longer part of.
        (activityListeners.keys - ids).forEach {
            activityListeners.remove(it)?.remove()
            activitiesByEvent.remove(it)
        }

        // Start listening to the activities of newly joined events.
        (ids - activityListeners.keys).forEach { eventId ->
            activityListeners[eventId] = db.collection("activities")
                .whereEqualTo("eventId", eventId)
                .addSnapshotListener { snap, e ->
                    if (e != null || snap == null) return@addSnapshotListener
                    activitiesByEvent[eventId] = snap.documents.mapNotNull { d ->
                        val start = d.getTimestamp("startTime")?.toDate()?.time
                            ?: return@mapNotNull null
                        ReminderItem(
                            id = d.id,
                            title = d.getString("title").orEmpty(),
                            venue = d.getString("venue").orEmpty(),
                            startMillis = start
                        )
                    }
                    resync()
                }
        }
        resync()
    }

    // Only schedules once everything has loaded, so a half-loaded state never cancels good alarms.
    private fun resync() {
        val selected = selectedIds ?: return
        if (joinedIds.any { it !in activitiesByEvent }) return
        val items = activitiesByEvent.values.flatten().filter { it.id in selected }
        ReminderScheduler.sync(getApplication(), items)
    }

    // Stops listening. Does NOT cancel alarms; sign-out does that.
    fun stop() {
        myProgramListener?.remove()
        myProgramListener = null
        activityListeners.values.forEach { it.remove() }
        activityListeners.clear()
        activitiesByEvent.clear()
        selectedIds = null
        joinedIds = emptySet()
    }

    override fun onCleared() {
        stop()
        super.onCleared()
    }
}
