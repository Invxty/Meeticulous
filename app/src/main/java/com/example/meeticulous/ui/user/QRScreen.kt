package com.example.meeticulous.ui.user

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.meeticulous.ui.theme.JournalPalette
import com.example.meeticulous.ui.theme.VanillaCream
import com.example.meeticulous.viewmodel.CardCodec
import com.example.meeticulous.viewmodel.Connection
import com.example.meeticulous.viewmodel.ProfileViewModel
import com.example.meeticulous.viewmodel.QRViewModel
import com.example.meeticulous.viewmodel.ScanOutcome
import com.example.meeticulous.viewmodel.Social
import com.example.meeticulous.viewmodel.UserProfile
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = JournalPalette.Ink
private val InkSoft = JournalPalette.InkSoft
private val Cream = JournalPalette.Cream
private val Accent = JournalPalette.Accent
private val Rose = JournalPalette.Rose
private val Plum = JournalPalette.Plum
private val Blush = JournalPalette.Blush

/**
 * The scanner screen, forced to portrait. The library's own CaptureActivity opens in landscape.
 * Needs the matching <activity> entry in AndroidManifest.xml (see the note in the reply).
 */
class PortraitCaptureActivity : CaptureActivity()

/** An attendee card being shown in a dialog. [fresh] is true right after scanning. */
private data class Detail(val uid: String, val profile: UserProfile, val fresh: Boolean)

@Composable
fun QRScreen(
    vm: QRViewModel = viewModel(),
    profileVm: ProfileViewModel = viewModel()
) {
    val profile by profileVm.profile.collectAsState()
    val email by profileVm.email.collectAsState()
    val connections by vm.connections.collectAsState()

    var tab by rememberSaveable { mutableStateOf(0) }
    var showBigQr by rememberSaveable { mutableStateOf(false) }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var confirmRemove by remember { mutableStateOf<Detail?>(null) }
    var alreadyScanned by remember { mutableStateOf<Detail?>(null) }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun toast(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    // My QR: a contact card that also carries my app id. Photos are too big for a QR, so they're left out.
    val qr: ImageBitmap? = remember(profile, vm.uid) {
        vm.uid?.let { qrBitmap(CardCodec.encode(it, profile)) }?.asImageBitmap()
    }

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { raw ->
            // Who was already in the list before this scan, so a repeat scan can be told apart.
            val knownUids = connections.map { it.uid }.toSet()
            vm.handleScan(raw) { outcome ->
                when (outcome) {
                    is ScanOutcome.Saved -> {
                        tab = 1
                        if (outcome.uid in knownUids) {
                            alreadyScanned = Detail(outcome.uid, outcome.profile, fresh = false)
                        } else {
                            detail = Detail(outcome.uid, outcome.profile, fresh = true)
                        }
                    }
                    ScanOutcome.Invalid -> toast("That isn’t a Meeticulous attendee QR.")
                    ScanOutcome.Self -> toast("That’s your own QR code.")
                    is ScanOutcome.Failed -> toast(outcome.message)
                }
            }
        }
    }
    fun startScan() {
        scanLauncher.launch(
            ScanOptions().apply {
                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                setPrompt("Point your camera at an attendee’s QR code")
                setBeepEnabled(false)
                setOrientationLocked(true)
                setCaptureActivity(PortraitCaptureActivity::class.java)
            }
        )
    }

    val dateFormat = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    // Starts in vanilla cream so there is no visible edge at the top, then eases into the tints.
                    0f to VanillaCream,
                    0.22f to Plum.light,
                    0.6f to Blush.light,
                    1f to Rose.soft
                )
            )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text("Connect", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = Ink)
                Text("Share your card and collect attendees.", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
            }

            Button(
                onClick = { startScan() },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Rose.mid, contentColor = Ink),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Rose.deep)
            ) { Text("Scan QR", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium) }

            PillTabs(
                selected = tab,
                labels = listOf("My Card", "Scanned · ${connections.size}"),
                onSelect = { tab = it }
            )

            if (tab == 0) {
                DashFolder(label = "My card", tone = Rose) {
                    val nothingYet = profile.firstName.isBlank() && profile.lastName.isBlank() &&
                            profile.username.isBlank() && Social.values().all { it.url(profile) == null }
                    if (nothingYet) {
                        Text(
                            "Add your name and socials in the Profile tab so attendees can connect with you.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSoft
                        )
                    }
                    CardBody(
                        profile = profile,
                        fallbackInitial = email.firstOrNull()?.uppercase() ?: "♡",
                        qr = qr,
                        onQrClick = { showBigQr = true },
                        showSocialButtons = false, // it's my own card, nothing to connect to
                        onLinkError = { toast("Couldn’t open that link.") }
                    )
                }
            } else {
                DashFolder(label = "Scanned attendees", tone = Plum) {
                    if (connections.isEmpty()) {
                        Text(
                            "No one yet. Tap Scan QR and point your camera at an attendee’s code.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Ink
                        )
                    } else {
                        connections.forEach { c ->
                            ConnectionRow(c, dateFormat) { detail = Detail(c.uid, c.profile, fresh = false) }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
        )
    }

    // ── Big QR ───────────────────────────────────────────────────────────
    if (showBigQr && qr != null) {
        AlertDialog(
            onDismissRequest = { showBigQr = false },
            containerColor = Cream,
            title = { Text("My QR", color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = {
                Image(
                    bitmap = qr,
                    contentDescription = "My QR code",
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(12.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = { showBigQr = false }) { Text("Close", color = Ink, fontWeight = FontWeight.Bold) }
            }
        )
    }

    // ── Attendee card ────────────────────────────────────────────────────
    detail?.let { d ->
        AttendeeDialog(
            detail = d,
            vm = vm,
            onClose = { detail = null },
            onRemove = { confirmRemove = d },
            onLinkError = { toast("Couldn’t open that link.") }
        )
    }

    // ── Already scanned ──────────────────────────────────────────────────
    alreadyScanned?.let { d ->
        AlertDialog(
            onDismissRequest = { alreadyScanned = null },
            containerColor = Cream,
            title = { Text("Already scanned", color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = { Text("${displayNameOf(d.profile)} is already in your scanned attendees.", color = InkSoft) },
            dismissButton = {
                TextButton(onClick = { alreadyScanned = null }) { Text("Close", color = InkSoft) }
            },
            confirmButton = {
                TextButton(onClick = { alreadyScanned = null; detail = d }) {
                    Text("View card", color = Ink, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // ── Confirm removal ──────────────────────────────────────────────────
    confirmRemove?.let { d ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null }, // tap outside / back = keep them
            containerColor = Cream,
            title = { Text("Remove this attendee?", color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    "${displayNameOf(d.profile)} will be removed from your scanned attendees. " +
                            "You can scan their QR code again to add them back.",
                    color = InkSoft
                )
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = null }) { Text("Cancel", color = InkSoft) }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.removeConnection(d.uid)
                    confirmRemove = null
                    detail = null
                    toast("Removed from scanned attendees")
                }) { Text("Remove", color = Accent, fontWeight = FontWeight.Bold) }
            }
        )
    }
}

// ───────────────────────── Pieces ─────────────────────────

@Composable
private fun PillTabs(selected: Int, labels: List<String>, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.5f))
            .border(1.dp, Rose.deep.copy(alpha = 0.5f), shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { i, label ->
            val isSelected = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isSelected) Rose.mid else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                    color = if (isSelected) Ink else InkSoft
                )
            }
        }
    }
}

/** Photo, name, username, "Connect on …" buttons and, for my own card, the QR code. */
@Composable
private fun CardBody(
    profile: UserProfile,
    fallbackInitial: String,
    qr: ImageBitmap?,
    onQrClick: (() -> Unit)?,
    onLinkError: () -> Unit,
    showSocialButtons: Boolean = true
) {
    val uriHandler = LocalUriHandler.current
    val photo = remember(profile.photo) { decodeBase64Image(profile.photo) }

    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CardAvatar(photo, initialsOf(profile, fallbackInitial), 96.dp)
        Text(
            displayNameOf(profile),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Ink,
            textAlign = TextAlign.Center
        )
        if (profile.username.isNotBlank()) {
            Text("@${profile.username}", style = MaterialTheme.typography.bodyMedium, color = InkSoft)
        }

        if (showSocialButtons) Social.values().forEach { social ->
            social.url(profile)?.let { url ->
                OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri(url) }.onFailure { onLinkError() } },
                    modifier = Modifier.fillMaxWidth(),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Rose.deep)
                ) { Text("Connect on ${social.label}", color = Ink, fontWeight = FontWeight.Bold) }
            }
        }

        if (qr != null) {
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier
                    .size(220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .then(
                        if (onQrClick != null) Modifier.clickable(onClickLabel = "Enlarge QR code", role = Role.Button, onClick = onQrClick)
                        else Modifier
                    )
                    .padding(10.dp)
            ) {
                Image(
                    bitmap = qr,
                    contentDescription = "My QR code",
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Text(
                if (onQrClick != null) "Scan to connect with me · tap to enlarge" else "Scan to connect",
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft
            )
        }
    }
}

@Composable
private fun CardAvatar(photo: ImageBitmap?, initials: String, size: Dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Rose.light, Rose.mid)))
            .border(2.dp, Rose.deep, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                initials,
                style = if (size >= 80.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Ink
            )
        }
    }
}

@Composable
private fun ConnectionRow(c: Connection, dateFormat: SimpleDateFormat, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.7f))
            .clickable(onClickLabel = "Open ${displayNameOf(c.profile)}’s card", role = Role.Button, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CardAvatar(null, initialsOf(c.profile, "♡"), 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(displayNameOf(c.profile), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Ink, maxLines = 1)
            val sub = buildString {
                if (c.profile.username.isNotBlank() && c.profile.firstName.isNotBlank()) append("@${c.profile.username}  ·  ")
                if (c.scannedAt > 0) append(dateFormat.format(Date(c.scannedAt)))
            }
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = InkSoft, maxLines = 1)
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = InkSoft)
    }
}

@Composable
private fun AttendeeDialog(
    detail: Detail,
    vm: QRViewModel,
    onClose: () -> Unit,
    onRemove: () -> Unit,
    onLinkError: () -> Unit
) {
    // Show what we have right away, then swap in the live profile (with photo) when it arrives.
    var live by remember(detail.uid) { mutableStateOf<UserProfile?>(null) }
    LaunchedEffect(detail.uid) { vm.loadProfile(detail.uid) { live = it } }
    val shown = live ?: detail.profile

    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Cream,
        title = {
            Text(if (detail.fresh) "Saved" else "Attendee card", color = Ink, fontWeight = FontWeight.ExtraBold)
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (detail.fresh) {
                    Text("Added to your scanned attendees.", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                }
                CardBody(shown, "♡", qr = null, onQrClick = null, onLinkError = onLinkError)
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("Close", color = Ink, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onRemove) { Text("Remove", color = Accent, fontWeight = FontWeight.Bold) }
        }
    )
}

// ───────────────────────── Helpers ─────────────────────────

private fun displayNameOf(p: UserProfile): String {
    val full = listOf(p.firstName, p.lastName).filter { it.isNotBlank() }.joinToString(" ")
    return full.ifBlank { if (p.username.isNotBlank()) "@${p.username}" else "Attendee" }
}

private fun initialsOf(p: UserProfile, fallback: String): String {
    val letters = listOf(p.firstName, p.lastName).mapNotNull { it.trim().firstOrNull() }
    return when {
        letters.isNotEmpty() -> letters.joinToString("").uppercase()
        p.username.isNotBlank() -> p.username.first().uppercase()
        else -> fallback
    }
}

private fun decodeBase64Image(base64: String): ImageBitmap? {
    if (base64.isBlank()) return null
    return runCatching {
        val bytes = Base64.decode(base64, Base64.NO_WRAP)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

/** Black-on-white QR code, drawn at [size] px with a 1-module quiet zone. */
internal fun qrBitmap(text: String, size: Int = 768): Bitmap? = runCatching {
    val hints = mapOf(
        EncodeHintType.MARGIN to 1,
        EncodeHintType.CHARACTER_SET to "UTF-8",
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
    )
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
    val w = matrix.width
    val h = matrix.height
    val pixels = IntArray(w * h) { i ->
        if (matrix.get(i % w, i / w)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
    Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}.getOrNull()