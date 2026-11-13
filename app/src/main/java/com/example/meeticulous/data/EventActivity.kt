package com.example.meeticulous.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

data class EventActivity(
    @DocumentId val id: String = "",
    val title: String = "",
    val startTime: Timestamp? = null,
    val endTime: Timestamp? = null,
    val venue: String = "",
    val speaker: String = "",
    val description: String = "",
    val lastUpdated: Timestamp? = null,
    val eventId: String = ""
)