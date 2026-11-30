package com.example.meeticulous.push

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.meeticulous.MainActivity
import com.example.meeticulous.R
import java.text.SimpleDateFormat
import java.util.Locale

// Runs when a reminder alarm fires, even if the app is closed.
class ReminderReceiver : BroadcastReceiver() {

    @SuppressLint("MissingPermission") // the permission is checked below
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id") ?: return
        val title = intent.getStringExtra("title").orEmpty().ifBlank { "Your activity" }
        val venue = intent.getStringExtra("venue").orEmpty()
        val start = intent.getLongExtra("start", 0L)

        // Rounded, so a reminder that fires 5 minutes early says "5 minutes", not "4".
        val minutes = Math.round((start - System.currentTimeMillis()) / 60000.0).toInt()
        val whenText = when {
            minutes <= 0 -> "is starting now"
            minutes == 1 -> "starts in 1 minute"
            else -> "starts in $minutes minutes"
        }
        val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(start)
        val body = if (venue.isNotBlank()) "$time · $venue" else time

        // Tapping opens the Program tab.
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("screen", "program")
        }
        val tap = PendingIntent.getActivity(
            context, id.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        NotificationSetup.createChannel(context) // the app process may have been started just for this alarm

        val notification = NotificationCompat.Builder(context, NotificationSetup.REMINDER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher) // replace with a white notification icon later
            .setContentTitle("$title $whenText")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()

        val allowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (allowed) {
            NotificationManagerCompat.from(context).notify(id.hashCode(), notification)
        }
    }
}
