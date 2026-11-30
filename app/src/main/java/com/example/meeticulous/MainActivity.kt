package com.example.meeticulous

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.meeticulous.ui.MeeticulousRoot
import com.example.meeticulous.ui.theme.MeeticulousTheme
import com.example.meeticulous.viewmodel.SessionState
import android.content.Intent
import com.example.meeticulous.push.NotificationSetup
import com.example.meeticulous.push.PushNavigation


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SessionState.loadOrganizerMode(this)
        NotificationSetup.createChannel(this)
        PushNavigation.handle(intent)
        enableEdgeToEdge()

        setContent {
            MeeticulousTheme {
                MeeticulousRoot()
            }
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        PushNavigation.handle(intent)
    }
}
