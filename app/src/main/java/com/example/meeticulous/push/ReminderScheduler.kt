package com.example.meeticulous.push

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

data class ReminderItem(
    val id: String,
    val title: String,
    val venue: String,
    val startMillis: Long
)

// Schedules one alarm per activity, 5 minutes before it starts. Works offline.
object ReminderScheduler {
    const val LEAD_MILLIS = 5 * 60 * 1000L
    private const val PREFS = "meeticulous_reminders"
    private const val KEY_ITEMS = "items"
    private const val ACTION = "com.example.meeticulous.REMINDER"

    // Keeps scheduled alarms in sync with the current upcoming activities.
    fun sync(context: Context, wanted: List<ReminderItem>) {
        val now = System.currentTimeMillis()
        val upcoming = wanted.filter { it.startMillis - LEAD_MILLIS > now }
        val keep = upcoming.map { it.id }.toSet()

        load(context).filter { it.id !in keep }.forEach { cancel(context, it.id) }
        upcoming.forEach { schedule(context, it) }
        save(context, upcoming)
    }

    // Alarms are wiped when the phone restarts. BootReceiver calls this to restore them.
    fun rescheduleSaved(context: Context) {
        val now = System.currentTimeMillis()
        val items = load(context).filter { it.startMillis - LEAD_MILLIS > now }
        items.forEach { schedule(context, it) }
        save(context, items)
    }

    // Used on sign-out so the next account on this phone doesn't get the old user's reminders.
    fun cancelAll(context: Context) {
        load(context).forEach { cancel(context, it.id) }
        save(context, emptyList())
    }

    // The data URI makes each activity's alarm unique, so one can be updated or cancelled alone.
    private fun baseIntent(context: Context, id: String) =
        Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION
            data = Uri.parse("meeticulous://reminder/${Uri.encode(id)}")
        }

    @SuppressLint("ScheduleExactAlarm")
    private fun schedule(context: Context, item: ReminderItem) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = baseIntent(context, item.id).apply {
            putExtra("id", item.id)
            putExtra("title", item.title)
            putExtra("venue", item.venue)
            putExtra("start", item.startMillis)
        }
        val pending = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = item.startMillis - LEAD_MILLIS

        val canBeExact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
        try {
            if (canBeExact) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                // Without the exact-alarm permission Android may delay this by a few minutes.
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    private fun cancel(context: Context, id: String) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(
            context, 0, baseIntent(context, id), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pending != null) {
            alarms.cancel(pending)
            pending.cancel()
        }
    }

    private fun save(context: Context, items: List<ReminderItem>) {
        val array = JSONArray()
        items.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("venue", it.venue)
                    .put("start", it.startMillis)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    private fun load(context: Context): List<ReminderItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ITEMS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).map {
                val o = array.getJSONObject(it)
                ReminderItem(
                    id = o.getString("id"),
                    title = o.optString("title"),
                    venue = o.optString("venue"),
                    startMillis = o.getLong("start")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
