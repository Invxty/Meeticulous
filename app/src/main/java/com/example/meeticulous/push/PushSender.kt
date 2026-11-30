package com.example.meeticulous.push

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

// Asks the push server to send the FCM message for an announcement that was just saved.
object PushSender {

    private const val ENDPOINT = "https://push-server-46hw.onrender.com/notify"

    fun send(announcementId: String) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        user.getIdToken(false).addOnSuccessListener { result ->
            thread { // network calls can't run on the main thread
                try {
                    val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        doOutput = true
                        connectTimeout = 15000
                        readTimeout = 60000 // allows time for a sleeping free server to wake
                        setRequestProperty("Authorization", "Bearer ${result.token}")
                        setRequestProperty("Content-Type", "application/json")
                    }
                    conn.outputStream.use {
                        it.write("""{"announcementId":"$announcementId"}""".toByteArray())
                    }
                    Log.d("PushSender", "Server replied ${conn.responseCode}")
                    conn.disconnect()
                } catch (e: Exception) {
                    // The announcement is already saved, so attendees still see it in Alerts.
                    Log.w("PushSender", "Push request failed", e)
                }
            }
        }
    }
}
