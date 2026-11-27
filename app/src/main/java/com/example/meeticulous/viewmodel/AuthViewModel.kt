package com.example.meeticulous.viewmodel

import android.content.Context
import android.util.Log
import android.util.Patterns
import androidx.lifecycle.ViewModel
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AuthViewModel : ViewModel() {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    private val _user = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val user: StateFlow<FirebaseUser?> = _user

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private val _isEmailVerified = MutableStateFlow(auth.currentUser?.isEmailVerified == true)
    val isEmailVerified: StateFlow<Boolean> = _isEmailVerified

    @Volatile
    private var signingUp = false

    private val authListener = FirebaseAuth.AuthStateListener { fb ->
        if (!signingUp) {
            _user.value = fb.currentUser
            _isEmailVerified.value = fb.currentUser?.isEmailVerified == true
        }
    }

    init {
        auth.addAuthStateListener(authListener)
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authListener)
        super.onCleared()
    }

    fun clearError() {
        _error.value = null
    }

    fun clearMessage() {
        _message.value = null
    }

    private fun friendlyMessage(e: Exception): String = when (e) {
        is FirebaseAuthInvalidUserException ->
            "No account found for this email, or it was disabled."
        is FirebaseAuthInvalidCredentialsException ->
            "Incorrect email or password."
        is FirebaseAuthUserCollisionException ->
            "An account with this email already exists."
        is FirebaseAuthWeakPasswordException ->
            "That password is too weak. Use at least 6 characters with a mix of letters and numbers."
        is FirebaseTooManyRequestsException ->
            "Too many attempts. Wait a few minutes and try again."
        is FirebaseNetworkException ->
            "No internet connection. Check your Wi-Fi or mobile data."
        else -> e.localizedMessage ?: "Something went wrong. Please try again."
    }

    private fun isValidEmail(email: String): Boolean =
        Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()

    fun signIn(email: String, password: String) {
        if (_loading.value) return
        if (email.isBlank() || password.isBlank()) {
            _error.value = "Enter your email and password."
            return
        }
        if (!isValidEmail(email)) {
            _error.value = "Enter a valid email address."
            return
        }
        _loading.value = true
        _error.value = null
        _message.value = null
        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener {
                _loading.value = false
            }
            .addOnFailureListener {
                Log.e("Auth", "Sign-in failed", it)
                _error.value = friendlyMessage(it)
                _loading.value = false
            }
    }

    fun signUp(firstName: String, lastName: String, email: String, password: String, confirmPassword: String) {
        if (_loading.value) return

        val first = firstName.trim()
        val last = lastName.trim()
        if (first.isBlank() || last.isBlank()) {
            _error.value = "Enter your first and last name."
            return
        }
        if (email.isBlank() || password.length < 6) {
            _error.value = "Enter your email and a password of at least 6 characters."
            return
        }
        if (password != confirmPassword) {
            _error.value = "Passwords don't match."
            return
        }
        if (!isValidEmail(email)) {
            _error.value = "Enter a valid email address."
            return
        }
        _loading.value = true
        _error.value = null
        _message.value = null
        signingUp = true
        val fullName = "$first $last"

        auth.createUserWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                val newUser = result.user
                if (newUser == null) {
                    finishSignUp(errorText = "Account was created but could not be loaded. Please sign in.")
                    return@addOnSuccessListener
                }

                newUser.updateProfile(userProfileChangeRequest { displayName = fullName })
                    .addOnFailureListener { Log.w("Auth", "Could not set displayName", it) }

                val profile = hashMapOf(
                    "firstName" to first,
                    "lastName" to last,
                    "name" to fullName,
                    "email" to email.trim(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                db.collection("profiles").document(newUser.uid).set(profile)
                    .addOnSuccessListener {
                        newUser.sendEmailVerification()
                            .addOnFailureListener { Log.w("Auth", "Verification email failed", it) }
                        finishSignUp()
                    }
                    .addOnFailureListener { e ->
                        Log.e("Auth", "Profile write failed", e)
                        newUser.delete().addOnCompleteListener {
                            auth.signOut()
                            finishSignUp(errorText = "We couldn't save your profile. Please try again.")
                        }
                    }
            }
            .addOnFailureListener {
                Log.e("Auth", "Sign-up failed", it)
                finishSignUp(errorText = friendlyMessage(it))
            }
    }

    private fun finishSignUp(errorText: String? = null) {
        signingUp = false
        if (errorText != null) _error.value = errorText
        _user.value = auth.currentUser
        _isEmailVerified.value = auth.currentUser?.isEmailVerified == true
        _loading.value = false
    }

    fun sendPasswordReset(email: String, context: Context) {
        if (_loading.value) return
        if (email.isBlank() || !isValidEmail(email)) {
            _error.value = "Enter a valid email address."
            return
        }
        val normalizedEmail = email.trim().lowercase()
        val emailKey = MessageDigest.getInstance("SHA-256")
            .digest(normalizedEmail.toByteArray())
            .joinToString("") { byte -> "%02x".format(byte) }
        val preferences = context.applicationContext.getSharedPreferences("password_reset_limits", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val remainingMillis = 10 * 60_000L - (now - preferences.getLong(emailKey, 0L))
        if (remainingMillis > 0L) {
            val remainingSeconds = (remainingMillis + 999L) / 1_000L
            _error.value = "Please wait $remainingSeconds seconds before requesting another reset email."
            return
        }
        preferences.edit().putLong(emailKey, now).apply()
        _loading.value = true
        _error.value = null
        _message.value = null
        auth.sendPasswordResetEmail(normalizedEmail)
            .addOnSuccessListener {
                _message.value = "If an account exists for this email, a reset link has been sent."
                _loading.value = false
            }
            .addOnFailureListener {
                Log.e("Auth", "Password reset failed", it)
                _error.value = friendlyMessage(it)
                _loading.value = false
            }
    }

    fun sendVerificationEmail() {
        val current = auth.currentUser
        if (current == null) {
            _error.value = "You need to be signed in to verify your email."
            return
        }
        if (_loading.value) return
        _loading.value = true
        _error.value = null
        current.sendEmailVerification()
            .addOnSuccessListener {
                _message.value = "Verification email sent to ${current.email}."
                _loading.value = false
            }
            .addOnFailureListener {
                Log.e("Auth", "Verification email failed", it)
                _error.value = friendlyMessage(it)
                _loading.value = false
            }
    }

    fun refreshEmailVerified() {
        auth.currentUser?.reload()?.addOnCompleteListener {
            _isEmailVerified.value = auth.currentUser?.isEmailVerified == true
        }
    }

    fun signOut() {
        auth.signOut()
    }
}