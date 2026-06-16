package com.superbazaar.admin.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@HiltViewModel
class AdminLoginViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : ViewModel() {

    private val _state = MutableStateFlow(AdminLoginState())
    val state: StateFlow<AdminLoginState> = _state.asStateFlow()

    fun onEmailChange(email: String) {
        _state.update { it.copy(email = email, error = null) }
    }

    fun onPasswordChange(password: String) {
        _state.update { it.copy(password = password, error = null) }
    }

    fun togglePasswordVisibility() {
        _state.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun loginAdmin() {
        val email = _state.value.email.trim()
        val password = _state.value.password.trim()

        if (email.isBlank() || password.isBlank()) {
            _state.update { it.copy(error = "Please enter both email and password.") }
            return
        }

        _state.update { it.copy(isLoading = true, error = null, isSuccess = false) }

        viewModelScope.launch {
            try {
                val authResult = auth.signInWithEmailAndPassword(email, password).await()
                val user = authResult.user

                if (user != null) {
                    val userDoc = firestore.collection("users")
                        .document(user.uid)
                        .get()
                        .await()

                    if (userDoc.exists()) {
                        val role = userDoc.getString("role") ?: ""

                        // Strict check for "admin" role
                        if (role.equals("admin", ignoreCase = true)) {
                            _state.update { it.copy(isLoading = false, isSuccess = true) }
                        } else {
                            // ENTERPRISE SECURITY FIX: Do not reveal the user's actual role.
                            auth.signOut()
                            _state.update { 
                                it.copy(
                                    isLoading = false,
                                    error = "Access Denied: Invalid credentials or insufficient authorization clearance."
                                )
                            }
                        }
                    } else {
                        auth.signOut()
                        _state.update { 
                            it.copy(isLoading = false, error = "Access Denied: Invalid credentials or insufficient authorization clearance.")
                        }
                    }
                }
            } catch (e: Exception) {
                // Generic error for wrong passwords/emails to prevent email enumeration
                _state.update {
                    it.copy(isLoading = false, error = "Access Denied: Invalid credentials or insufficient authorization clearance.") 
                }
            }
        }
    }

    fun onNavigationHandled() {
        _state.update { it.copy(isSuccess = false, isLoading = false) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun resetState() {
        _state.update { AdminLoginState() }
    }
}
