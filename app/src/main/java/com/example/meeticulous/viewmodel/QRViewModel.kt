package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An attendee this user has scanned. Stored at profiles/{myUid}/connections/{theirUid}. */
data class Connection(val uid: String, val profile: UserProfile, val scannedAt: Long)

sealed interface ScanOutcome {
    data class Saved(val uid: String, val profile: UserProfile) : ScanOutcome
    object Invalid : ScanOutcome
    object Self : ScanOutcome
    data class Failed(val message: String) : ScanOutcome
}

/** What a scanned QR decodes to before we look the person up. */
data class ScannedCard(val uid: String, val profile: UserProfile)

enum class Social(val label: String, private val baseUrl: String) {
    LinkedIn("LinkedIn", "https://www.linkedin.com/in/"),
    Instagram("Instagram", "https://www.instagram.com/"),
    Facebook("Facebook", "https://www.facebook.com/"),
    GitHub("GitHub", "https://github.com/");

    fun valueIn(p: UserProfile): String = when (this) {
        LinkedIn -> p.linkedin
        Instagram -> p.instagram
        Facebook -> p.facebook
        GitHub -> p.github
    }

    /**
     * Turns what the user typed (a full link or just a username) into an http(s) link.
     * The result is always http(s), so a hostile QR can't smuggle in another kind of link.
     */
    fun url(p: UserProfile): String? {
        val t = valueIn(p).trim()
        if (t.isEmpty()) return null
        return when {
            t.startsWith("http://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true) -> t
            t.contains('/') || t.startsWith("www.", ignoreCase = true) -> "https://$t"
            else -> baseUrl + t.removePrefix("@")
        }
    }
}

/**
 * The QR holds a vCard, so any phone camera can read it as a contact. It also carries the user's
 * app id, which lets this app load the live profile (with photo) when an attendee scans it.
 * The photo itself is too big for a QR code, so it is not included.
 */
object CardCodec {
    private val UidPattern = Regex("^[A-Za-z0-9_-]{1,128}$")

    fun encode(uid: String, p: UserProfile): String {
        val full = listOf(p.firstName, p.lastName).filter { it.isNotBlank() }.joinToString(" ")
        val lines = mutableListOf(
            "BEGIN:VCARD",
            "VERSION:3.0",
            "N:${esc(p.lastName)};${esc(p.firstName)};;;",
            "FN:${esc(full.ifBlank { p.username.ifBlank { "Meeticulous attendee" } })}"
        )
        if (p.username.isNotBlank()) lines += "NICKNAME:${esc(p.username)}"
        Social.values().forEach { s -> s.url(p)?.let { lines += "URL;TYPE=${s.label}:$it" } }
        lines += "X-MEETICULOUS-UID:${esc(uid)}"
        lines += "END:VCARD"
        return lines.joinToString("\r\n")
    }

    /** Returns null unless this is a Meeticulous attendee card. */
    fun decode(raw: String): ScannedCard? {
        val lines = raw.trim().split(Regex("\r?\n"))
        if (!lines.firstOrNull().orEmpty().trim().equals("BEGIN:VCARD", ignoreCase = true)) return null

        var uid: String? = null
        var first = ""
        var last = ""
        var username = ""
        val urls = mutableMapOf<Social, String>()

        for (line in lines) {
            val idx = line.indexOf(':')
            if (idx < 0) continue
            val head = line.substring(0, idx).split(';')
            val value = line.substring(idx + 1)
            when (head[0].uppercase()) {
                "N" -> {
                    val f = splitUnescaped(value, ';')
                    last = unesc(f.getOrElse(0) { "" })
                    first = unesc(f.getOrElse(1) { "" })
                }
                "NICKNAME" -> username = unesc(value)
                "X-MEETICULOUS-UID" -> uid = unesc(value).trim()
                "URL" -> {
                    val type = head.drop(1).firstOrNull { it.startsWith("TYPE=", ignoreCase = true) }?.substringAfter('=')
                    Social.values().firstOrNull { it.label.equals(type, ignoreCase = true) }?.let { urls[it] = value.trim() }
                }
            }
        }

        // The uid becomes a Firestore document id, so only accept plain ids.
        val id = uid?.takeIf { UidPattern.matches(it) } ?: return null
        return ScannedCard(
            uid = id,
            profile = UserProfile(
                firstName = first.take(100),
                lastName = last.take(100),
                username = username.take(100),
                linkedin = urls[Social.LinkedIn].orEmpty().take(100),
                instagram = urls[Social.Instagram].orEmpty().take(100),
                facebook = urls[Social.Facebook].orEmpty().take(100),
                github = urls[Social.GitHub].orEmpty().take(100)
            )
        )
    }

    private fun esc(s: String) = s
        .replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n")

    private fun unesc(s: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                val n = s[i + 1]
                out.append(if (n == 'n' || n == 'N') '\n' else n)
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }

    private fun splitUnescaped(s: String, sep: Char): List<String> {
        val parts = mutableListOf<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c == '\\' && i + 1 < s.length -> { cur.append(c).append(s[i + 1]); i += 2 }
                c == sep -> { parts += cur.toString(); cur.clear(); i++ }
                else -> { cur.append(c); i++ }
            }
        }
        parts += cur.toString()
        return parts
    }
}

/**
 * Accounts created at sign-up only have a single `name` field. Until the person saves their
 * profile (which writes firstName/lastName), split that name so their card isn't blank.
 */
private fun DocumentSnapshot.toProfile(includePhoto: Boolean): UserProfile {
    var first = getString("firstName").orEmpty()
    var last = getString("lastName").orEmpty()
    if (first.isBlank() && last.isBlank()) {
        val parts = getString("name").orEmpty().trim().split(Regex("\\s+"), limit = 2)
        first = parts.getOrElse(0) { "" }
        last = parts.getOrElse(1) { "" }
    }
    return UserProfile(
        firstName = first,
        lastName = last,
        username = getString("username").orEmpty(),
        linkedin = getString("linkedin").orEmpty(),
        instagram = getString("instagram").orEmpty(),
        facebook = getString("facebook").orEmpty(),
        github = getString("github").orEmpty(),
        photo = if (includePhoto) getString("photo").orEmpty() else ""
    )
}

class QRViewModel : ViewModel() {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    val uid: String? = auth.currentUser?.uid

    private val _connections = MutableStateFlow<List<Connection>>(emptyList())
    val connections: StateFlow<List<Connection>> = _connections.asStateFlow()

    private var listener: ListenerRegistration? = null

    private fun connectionsRef() =
        uid?.let { db.collection("profiles").document(it).collection("connections") }

    init {
        listener = connectionsRef()
            ?.orderBy("scannedAt", Query.Direction.DESCENDING)
            ?.addSnapshotListener { snap, e ->
                if (e != null || snap == null) return@addSnapshotListener
                _connections.value = snap.documents.map { d ->
                    Connection(
                        uid = d.id,
                        profile = d.toProfile(includePhoto = false),
                        scannedAt = d.getTimestamp("scannedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.toDate()?.time ?: 0L
                    )
                }
            }
    }

    /** Reads a scanned QR, saves that attendee, and reports what happened. */
    fun handleScan(raw: String, onOutcome: (ScanOutcome) -> Unit) {
        val me = uid ?: return onOutcome(ScanOutcome.Failed("Sign in to scan attendees."))
        val card = CardCodec.decode(raw) ?: return onOutcome(ScanOutcome.Invalid)
        if (card.uid == me) return onOutcome(ScanOutcome.Self)

        // Prefer the attendee's live profile (latest details and photo); fall back to what the QR held.
        db.collection("profiles").document(card.uid).get().addOnCompleteListener { task ->
            val snap = if (task.isSuccessful) task.result else null
            val profile = snap?.takeIf { it.exists() }?.toProfile(includePhoto = true) ?: card.profile
            save(card.uid, profile, onOutcome)
        }
    }

    private fun save(theirUid: String, p: UserProfile, onOutcome: (ScanOutcome) -> Unit) {
        val ref = connectionsRef()?.document(theirUid)
            ?: return onOutcome(ScanOutcome.Failed("Sign in to scan attendees."))
        val data = mapOf(
            "firstName" to p.firstName,
            "lastName" to p.lastName,
            "username" to p.username,
            "linkedin" to p.linkedin,
            "instagram" to p.instagram,
            "facebook" to p.facebook,
            "github" to p.github,
            "scannedAt" to FieldValue.serverTimestamp()
        )
        ref.set(data, SetOptions.merge())
            .addOnFailureListener { onOutcome(ScanOutcome.Failed("That attendee was not saved. Try again.")) }
        // Don't wait for the server, so scanning still feels instant (and works offline).
        onOutcome(ScanOutcome.Saved(theirUid, p))
    }

    /** Loads an attendee's current profile, photo included. */
    fun loadProfile(theirUid: String, onResult: (UserProfile?) -> Unit) {
        db.collection("profiles").document(theirUid).get().addOnCompleteListener { task ->
            val snap = if (task.isSuccessful) task.result else null
            onResult(snap?.takeIf { it.exists() }?.toProfile(includePhoto = true))
        }
    }

    fun removeConnection(theirUid: String) {
        connectionsRef()?.document(theirUid)?.delete()
    }

    override fun onCleared() {
        listener?.remove()
        super.onCleared()
    }
}