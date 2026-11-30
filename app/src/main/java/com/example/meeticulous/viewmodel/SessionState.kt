package com.example.meeticulous.viewmodel

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import android.content.Context
import androidx.core.content.edit

object SessionState {
    // Which side of the app the user signed in to. false = attendee, true = organizer.
    // Set by the toggle on the sign-in screen; cleared on sign-out.
    private val _organizerMode = MutableStateFlow(false)
    val organizerMode: StateFlow<Boolean> = _organizerMode.asStateFlow()

    private const val PREFS = "meeticulous_prefs"
    private const val KEY_ORGANIZER = "organizer_side"

    private val _pendingOrganizer = MutableStateFlow<Boolean?>(null)
    val pendingOrganizer: StateFlow<Boolean?> = _pendingOrganizer.asStateFlow()
    fun chooseOrganizerMode(on: Boolean) { _pendingOrganizer.value = on }

    fun loadOrganizerMode(context: Context) {
        _organizerMode.value = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ORGANIZER, false)
    }

    fun commitOrganizerMode(context: Context) {
        _pendingOrganizer.value?.let { switchOrganizerMode(context, it) }
        _pendingOrganizer.value = null
    }

    fun switchOrganizerMode(context: Context, on: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_ORGANIZER, on) }
        _organizerMode.value = on
    }

    // The event the attendee is viewing (Home, Program, Alerts follow this).
    private val _selectedEventIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedEventIds: StateFlow<Set<String>> = _selectedEventIds.asStateFlow()

    // The event the organizer is managing (the code card follows this).
    private val _managedEventId = MutableStateFlow<String?>(null)
    val managedEventId: StateFlow<String?> = _managedEventId.asStateFlow()

    private val _joined = MutableStateFlow<List<JoinedEvent>>(emptyList())
    val joined: StateFlow<List<JoinedEvent>> = _joined.asStateFlow()

    private val _joinedLoaded = MutableStateFlow(false)
    val joinedLoaded: StateFlow<Boolean> = _joinedLoaded.asStateFlow()

    private val _removedActiveEventId = MutableStateFlow<String?>(null)
    val removedActiveEventId: StateFlow<String?> = _removedActiveEventId.asStateFlow()

    val targetEventIds: Flow<List<String>> =
        combine(_selectedEventIds, _joined) { selected, all ->
            val ids = all.map { it.eventId }
            if (selected.isEmpty()) ids else ids.filter { it in selected }.ifEmpty { ids }
        }.distinctUntilChanged()

    fun selectEvent(id: String) { _selectedEventIds.value = setOf(id) }  // show only this event

    fun toggleEvent(id: String) {
        val next = _selectedEventIds.value.toMutableSet()
        if (!next.add(id)) next.remove(id)
        // Nothing selected, or everything selected, both mean "show all".
        _selectedEventIds.value = if (next.isEmpty() || next.size >= _joined.value.size) emptySet() else next
    }

    fun showAll() { _selectedEventIds.value = emptySet() }
    fun manageEvent(id: String?) { _managedEventId.value = id }
    fun reportManagedEventRemoved(id: String) {
        if (_managedEventId.value == id) {
            _managedEventId.value = null
            _removedActiveEventId.value = id
        }
    }

    fun setJoined(list: List<JoinedEvent>) {
        val previousIds = _joined.value.mapTo(mutableSetOf()) { it.eventId }
        val joinedIds = list.mapTo(mutableSetOf()) { it.eventId }
        val removedIds = previousIds - joinedIds
        val activeRemoved = removedIds.firstOrNull { it in _selectedEventIds.value }
            ?: removedIds.singleOrNull()?.takeIf { previousIds.size == 1 }
        if (activeRemoved != null) _removedActiveEventId.value = activeRemoved
        _joined.value = list
        _selectedEventIds.value = _selectedEventIds.value.intersect(joinedIds)
        _joinedLoaded.value = true
    }
    fun consumeRemovedActiveEvent() { _removedActiveEventId.value = null }
    fun clearJoined() {
        _joined.value = emptyList()
        _joinedLoaded.value = false
        _removedActiveEventId.value = null
    }
    fun reset() {
        _pendingOrganizer.value = null
        _organizerMode.value = false
        _selectedEventIds.value = emptySet()
        _managedEventId.value = null
        clearJoined()
    }
}