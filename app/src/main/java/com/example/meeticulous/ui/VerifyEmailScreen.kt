package com.example.meeticulous.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.VanillaCream
import com.example.meeticulous.viewmodel.AuthViewModel
import kotlinx.coroutines.delay

@Composable
fun VerifyEmailScreen(vm: AuthViewModel) {
    val user by vm.user.collectAsState()
    val loading by vm.loading.collectAsState()
    val message by vm.message.collectAsState()
    val error by vm.error.collectAsState()
    var checkedOnce by remember { mutableStateOf(false) }

    // Re-check every 4 seconds. The loop stops when this screen leaves the screen.
    LaunchedEffect(Unit) {
        while (true) {
            delay(4000)
            vm.refreshEmailVerified()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(JournalPalette.Cream)
            .systemBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Verify your email",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = JournalPalette.Title
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "We sent a link to ${user?.email.orEmpty()}. Open it, then come back here. " +
                    "Check your spam folder if you don't see it.",
            color = JournalPalette.InkSoft,
            textAlign = TextAlign.Center
        )

        message?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = JournalPalette.Title, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = JournalPalette.Accent, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        if (checkedOnce) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Not verified yet. Tap the link in your email, then try again.",
                color = JournalPalette.InkSoft,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { checkedOnce = true; vm.refreshEmailVerified() },
            colors = ButtonDefaults.buttonColors(
                containerColor = JournalPalette.Title,
                contentColor = VanillaCream
            ),
            modifier = Modifier.fillMaxWidth()
        ) { Text("I've verified my email", fontWeight = FontWeight.Bold) }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { vm.clearError(); vm.sendVerificationEmail() },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Resend email", color = JournalPalette.Title) }

        TextButton(onClick = { vm.clearError(); vm.clearMessage(); vm.signOut() }) {
            Text("Use a different account", color = JournalPalette.Title, fontWeight = FontWeight.Bold)
        }
    }
}