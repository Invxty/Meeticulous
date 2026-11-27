package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserProfile(
    val firstName: String = "",
    val lastName: String = "",
    val username: String = "",
    val linkedin: String = "",
    val instagram: String = "",
    val facebook: String = "",
    val github: String = "",
    /** Cropped profile photo as a Base64 JPEG (about 320x320). Empty when there is no photo. */
    val photo: String = ""
)

/**
 * Profile details live at profiles/{uid} (the owner-write rule already covers this path).
 * Email and password belong to Firebase Auth, so changing them asks for the current password first.
 */
class ProfileViewModel : ViewModel() {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    private val _profile = MutableStateFlow(UserProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _email = MutableStateFlow(auth.currentUser?.email.orEmpty())
    val email: StateFlow<String> = _email.asStateFlow()

    /** False for accounts that sign in without a password (e.g. Google). */
    val hasPassword: Boolean =
        auth.currentUser?.providerData?.any { it.providerId == EmailAuthProvider.PROVIDER_ID } == true

    private var listener: ListenerRegistration? = null

    private fun profileRef(): DocumentReference? =
        auth.currentUser?.uid?.let { db.collection("profiles").document(it) }

    init {
        val ref = profileRef()
        if (ref == null) {
            _isLoading.value = false
            _error.value = "Sign in to see your profile."
        } else {
            listener = ref.addSnapshotListener { snap, e ->
                _isLoading.value = false
                if (e != null) {
                    _error.value = e.localizedMessage ?: "Your profile could not be loaded."
                    return@addSnapshotListener
                }
                _error.value = null
                if (snap != null) {
                    var first = snap.getString("firstName").orEmpty()
                    var last = snap.getString("lastName").orEmpty()
                    if (first.isBlank() && last.isBlank()) {
                        // Sign-up stores a single `name`; use it until the profile is saved.
                        val parts = snap.getString("name").orEmpty().trim().split(Regex("\\s+"), limit = 2)
                        first = parts.getOrElse(0) { "" }
                        last = parts.getOrElse(1) { "" }
                    }
                    _profile.value = UserProfile(
                        firstName = first,
                        lastName = last,
                        username = snap.getString("username").orEmpty(),
                        linkedin = snap.getString("linkedin").orEmpty(),
                        instagram = snap.getString("instagram").orEmpty(),
                        facebook = snap.getString("facebook").orEmpty(),
                        github = snap.getString("github").orEmpty(),
                        photo = snap.getString("photo").orEmpty()
                    )
                }
            }
        }
        // Pick up an email change that was confirmed from the verification link.
        auth.currentUser?.reload()?.addOnSuccessListener {
            _email.value = auth.currentUser?.email.orEmpty()
        }
    }

    /** Merges only these fields, so anything else stored on the profile document is kept. */
    fun saveProfile(p: UserProfile, onResult: (String?) -> Unit) {
        val ref = profileRef() ?: return onResult("Sign in to save your profile.")
        val saved = p.copy(
            firstName = p.firstName.trim(),
            lastName = p.lastName.trim(),
            username = p.username.trim(),
            linkedin = p.linkedin.trim(),
            instagram = p.instagram.trim(),
            facebook = p.facebook.trim(),
            github = p.github.trim()
        )
        val data = mapOf(
            "firstName" to saved.firstName,
            "lastName" to saved.lastName,
            "username" to saved.username,
            "linkedin" to saved.linkedin,
            "instagram" to saved.instagram,
            "facebook" to saved.facebook,
            "github" to saved.github,
            "photo" to saved.photo,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(data, SetOptions.merge())
            .addOnSuccessListener {
                _profile.value = saved
                onResult(null)
            }
            .addOnFailureListener { onResult("Your profile was not saved. Try again.") }
    }

    /** Sends a confirmation link to [newEmail]; the sign-in email changes once it is confirmed. */
    fun changeEmail(newEmail: String, currentPassword: String, onResult: (String?) -> Unit) {
        val user = auth.currentUser
        val oldEmail = user?.email
        if (user == null || oldEmail == null) return onResult("Sign in again to change your email.")
        user.reauthenticate(EmailAuthProvider.getCredential(oldEmail, currentPassword))
            .addOnSuccessListener {
                user.verifyBeforeUpdateEmail(newEmail)
                    .addOnSuccessListener { onResult(null) }
                    .addOnFailureListener { onResult(friendly(it)) }
            }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    fun changePassword(currentPassword: String, newPassword: String, onResult: (String?) -> Unit) {
        val user = auth.currentUser
        val email = user?.email
        if (user == null || email == null) return onResult("Sign in again to change your password.")
        user.reauthenticate(EmailAuthProvider.getCredential(email, currentPassword))
            .addOnSuccessListener {
                user.updatePassword(newPassword)
                    .addOnSuccessListener { onResult(null) }
                    .addOnFailureListener { onResult(friendly(it)) }
            }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    private fun friendly(e: Exception): String = when (e) {
        is FirebaseAuthWeakPasswordException -> "Choose a stronger password (at least 6 characters)."
        is FirebaseAuthInvalidCredentialsException -> "Your current password is incorrect."
        is FirebaseAuthUserCollisionException -> "That email is already used by another account."
        is FirebaseNetworkException -> "No connection. Check your internet and try again."
        else -> e.localizedMessage ?: "Something went wrong. Try again."
    }

    override fun onCleared() {
        listener?.remove()
        super.onCleared()
    }
}