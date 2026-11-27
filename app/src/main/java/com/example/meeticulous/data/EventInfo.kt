package com.example.meeticulous.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

data class EventInfo(
    @DocumentId val id: String = "",
    val description: String = "",
    val date: Timestamp? = null,
    val venue: String = "",
    val name: String = "",
    val joinCode: String = "",
    val organizerId: String = "",
    val startTime: Timestamp? = null,
    val endTime: Timestamp? = null
)