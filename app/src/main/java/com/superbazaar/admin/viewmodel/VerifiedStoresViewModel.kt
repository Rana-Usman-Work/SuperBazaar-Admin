package com.superbazaar.admin.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.superbazaar.admin.data.model.Notification
import com.superbazaar.admin.data.model.StoreRequest
import com.superbazaar.admin.data.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

data class VerifiedStoresState(
    val stores: List<StoreRequest> = emptyList(),
    val isLoading: Boolean = false,
    val processingIds: Set<String> = emptySet(),
    val error: String? = null,
    val searchQuery: String = ""
)

@HiltViewModel
class VerifiedStoresViewModel @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val repository: AdminRepository
) : ViewModel() {

    private val _state = MutableStateFlow(VerifiedStoresState())
    val state: StateFlow<VerifiedStoresState> = _state.asStateFlow()

    private val _uiEvent = MutableSharedFlow<String>()
    val uiEvent: SharedFlow<String> = _uiEvent.asSharedFlow()

    private var storesListener: ListenerRegistration? = null
    private val vendorNameCache = mutableMapOf<String, String>()

    init {
        listenToVerifiedStores()
    }

    private fun listenToVerifiedStores() {
        _state.update { it.copy(isLoading = true) }
        storesListener?.remove()
        storesListener = firestore.collection("store_requests")
            .whereEqualTo("status", "approved")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _state.update { it.copy(error = error.message, isLoading = false) }
                    return@addSnapshotListener
                }

                viewModelScope.launch {
                    val stores = snapshot?.documents?.mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        val vendorId = data["userId"]?.toString() ?: ""
                        
                        var vendorName = data["vendorName"]?.toString() ?: ""
                        if (vendorId.isNotEmpty()) {
                            if (vendorNameCache.containsKey(vendorId)) {
                                vendorName = vendorNameCache[vendorId]!!
                            } else {
                                try {
                                    val userDoc = firestore.collection("users").document(vendorId).get().await()
                                    vendorName = userDoc.getString("name") ?: vendorName
                                    vendorNameCache[vendorId] = vendorName
                                } catch (e: Exception) {
                                    // Fallback to existing vendorName or Unknown
                                }
                            }
                        }

                        // Robust timestamp extraction
                        val ts = when (val t = data["timestamp"]) {
                            is com.google.firebase.Timestamp -> t.toDate().time
                            is Number -> t.toLong()
                            else -> 0L
                        }

                        StoreRequest(
                            firestoreId = doc.id,
                            userId = vendorId,
                            vendorName = vendorName.ifEmpty { "Unknown Vendor" },
                            storeName = data["storeName"]?.toString() ?: "Unknown Store",
                            category = data["category"]?.toString() ?: "General",
                            businessEmail = data["businessEmail"]?.toString() ?: "",
                            description = data["description"]?.toString() ?: "",
                            logoUrl = data["logoUrl"]?.toString() ?: "",
                            phoneNumber = data["phoneNumber"]?.toString() ?: "",
                            businessAddress = data["businessAddress"]?.toString() ?: "",
                            ntn = data["ntn"]?.toString() ?: "",
                            registrationFeePaid = (data["registrationFeePaid"] as? Number)?.toLong() ?: 0L,
                            paymentGateway = data["paymentGateway"]?.toString() ?: "",
                            status = data["status"]?.toString() ?: "approved",
                            isBlocked = data["isBlocked"] as? Boolean ?: false,
                            isDeactivated = data["isDeactivated"] as? Boolean ?: false,
                            timestamp = ts
                        )
                    } ?: emptyList()

                    _state.update { it.copy(stores = stores, isLoading = false) }
                }
            }
    }

    fun onSearchQueryChange(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun toggleBlockStore(store: StoreRequest, isBlocked: Boolean) {
        val storeId = store.firestoreId
        val vendorId = store.userId
        _state.update { it.copy(processingIds = it.processingIds + storeId) }
        viewModelScope.launch {
            try {
                repository.toggleStoreBlockStatus(storeId, vendorId, isBlocked)
                
                if (isBlocked && vendorId.isNotEmpty()) {
                    val notifId = firestore.collection("vendor_notifications").document().id
                    val notification = Notification(
                        id = notifId,
                        userId = vendorId,
                        title = "Storefront Restricted",
                        description = "Admin has restricted access to your store '${store.getSafeStoreName()}'. All active items are temporarily hidden from the marketplace.",
                        type = "store",
                        timestamp = System.currentTimeMillis()
                    )
                    repository.sendVendorNotification(notification)
                }

                _uiEvent.emit("${store.getSafeStoreName()} ${if (isBlocked) "blocked" else "unblocked"} successfully")
            } catch (e: Exception) {
                _uiEvent.emit("Action failed: ${e.message}")
            } finally {
                _state.update { it.copy(processingIds = it.processingIds - storeId) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        storesListener?.remove()
    }
}
