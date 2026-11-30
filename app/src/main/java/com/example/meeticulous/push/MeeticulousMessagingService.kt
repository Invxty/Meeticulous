package com.example.meeticulous.push

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.meeticulous.MainActivity
import com.example.meeticulous.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

// Receives pushes while the app is OPEN. When the app is closed or in the background,
// Android shows the notification by itself (using the channel set in the manifest).
class MeeticulousMessagingService : FirebaseMessagingService() {

    @SuppressLint("MissingPermission") // the permission is checked below
    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: "Meeticulous"
        val body = message.notification?.body ?: ""

        // Tapping the notification opens the app and carries the target screen and event id.
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("screen", message.data["screen"])
            putExtra("eventId", message.data["eventId"])
        }
        val tap = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NotificationSetup.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher) // replace with a white notification icon later
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body)) // long text expands
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()

        val allowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (allowed) {
            NotificationManagerCompat.from(this).notify(System.currentTimeMillis().toInt(), notification)
        }
    }
}
