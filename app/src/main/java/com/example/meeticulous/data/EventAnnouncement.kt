package com.example.meeticulous.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

data class EventAnnouncement(
    @DocumentId val id: String = "",
    val message: String = "",
    val timestamp: Timestamp? = null,
    val title: String ="",
    val eventId: String = ""
)