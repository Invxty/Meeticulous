package com.example.meeticulous.push

import com.google.firebase.messaging.FirebaseMessaging

// One FCM topic per event: event_<eventId>. A push sent to the topic reaches every joined attendee.
object EventTopics {
    private fun topic(eventId: String) = "event_$eventId"

    // Subscribing twice is harmless, so this can safely run on every start.
    fun subscribe(eventId: String) {
        FirebaseMessaging.getInstance().subscribeToTopic(topic(eventId))
    }


    // Deleting the token removes every topic subscription for this phone.
    // Call on sign-out so the next account doesn't receive the previous user's alerts.
    fun clearAll() {
        FirebaseMessaging.getInstance().deleteToken()
    }
}
