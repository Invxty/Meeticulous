package com.example.meeticulous.viewmodel

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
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

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _error.value = "Enter your email and password."
            return
        }
        _loading.value = true
        _error.value = null
        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener {
                _user.value = auth.currentUser
                _loading.value = false
            }
            .addOnFailureListener {
                _error.value = it.localizedMessage
                _loading.value = false
            }
    }

    fun signUp(name: String, email: String, password: String) {
        if (name.isBlank() || email.isBlank() || password.length < 6) {
            _error.value = "Enter your name, email, and a password of at least 6 characters."
            return
        }
        _loading.value = true
        _error.value = null
        auth.createUserWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                val uid = result.user?.uid
                if (uid == null) {
                    _loading.value = false
                    return@addOnSuccessListener
                }
                val profile = hashMapOf(
                    "name" to name.trim(),
                    "email" to email.trim(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                db.collection("profiles").document(uid).set(profile)
                    .addOnCompleteListener {
                        _user.value = auth.currentUser
                        _loading.value = false
                    }
            }
            .addOnFailureListener {
                _error.value = it.localizedMessage
                _loading.value = false
            }
    }

    fun signOut() {
        auth.signOut()
        _user.value = null
    }
}