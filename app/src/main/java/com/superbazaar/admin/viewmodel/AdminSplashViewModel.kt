package com.superbazaar.admin.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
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

data class SplashState(val error: String? = null)

@HiltViewModel
class AdminSplashViewModel @Inject constructor(
    application: Application,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SplashState())
    val uiState: StateFlow<SplashState> = _uiState.asStateFlow()

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false
        return when {
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true
            else -> false
        }
    }

    fun checkSession(onResult: (Boolean) -> Unit) {
        if (!isNetworkAvailable()) {
            _uiState.update { it.copy(error = "No Internet Connection") }
            return
        }

        _uiState.update { it.copy(error = null) }

        viewModelScope.launch {
            val user = auth.currentUser
            if (user == null) {
                onResult(false)
                return@launch
            }

            try {
                // Enterprise Security: Re-verify Admin Role on every cold start
                val userDoc = firestore.collection("users").document(user.uid).get().await()
                val role = userDoc.getString("role") ?: ""
                
                if (role.equals("admin", ignoreCase = true)) {
                    onResult(true)
                } else {
                    auth.signOut()
                    onResult(false)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Failed to connect to server.") }
            }
        }
    }
}
