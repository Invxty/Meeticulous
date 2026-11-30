package com.example.meeticulous.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationSetup {
    const val CHANNEL_ID = "announcements"          // pushes from organizers
    const val REMINDER_CHANNEL_ID = "reminders"     // local "starts in 5 minutes" reminders

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)

        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Announcements", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Event announcements and schedule changes"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(REMINDER_CHANNEL_ID, "Program reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminders shortly before activities you added to My Program"
            }
        )
    }
}
