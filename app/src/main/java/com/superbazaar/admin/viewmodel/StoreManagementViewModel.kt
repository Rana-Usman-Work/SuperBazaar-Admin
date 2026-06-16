package com.superbazaar.admin.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.superbazaar.admin.data.model.Notification
import com.superbazaar.admin.data.model.StoreRequest
import com.superbazaar.admin.utils.ImageUploader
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

data class StoreManagementState(
    val pendingRequests: List<StoreRequest> = emptyList(),
    val approvedStores: List<StoreRequest> = emptyList(),
    val rejectedStores: List<StoreRequest> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val processingIds: Set<String> = emptySet(),
    val profileImageUrl: String? = null,
    val isProfileLoading: Boolean = false
)

@HiltViewModel
class StoreManagementViewModel @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : ViewModel() {

    private val _state = MutableStateFlow(StoreManagementState())
    val state: StateFlow<StoreManagementState> = _state.asStateFlow()

    private val _uiEvent = MutableSharedFlow<String>()
    val uiEvent: SharedFlow<String> = _uiEvent.asSharedFlow()

    private var allPending = emptyList<StoreRequest>()
    private var allApproved = emptyList<StoreRequest>()
    private var allRejected = emptyList<StoreRequest>()
    
    private var storeListener: ListenerRegistration? = null
    private var profileListener: ListenerRegistration? = null
    private val vendorNameCache = mutableMapOf<String, String>()

    init {
        fetchStoreRequests()
        listenToProfile()
    }

    private fun fetchStoreRequests() {
        _state.update { it.copy(isLoading = true) }
        storeListener?.remove()
        storeListener = firestore.collection("store_requests")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _state.update { it.copy(isLoading = false) }
                    return@addSnapshotListener
                }
                
                viewModelScope.launch {
                    val allRequests = snapshot?.documents?.mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        var vendorName = data["vendorName"]?.toString() ?: ""
                        val vendorId = data["userId"]?.toString() ?: ""
                        
                        if (vendorName.isBlank() && vendorId.isNotBlank()) {
                            if (vendorNameCache.containsKey(vendorId)) {
                                vendorName = vendorNameCache[vendorId]!!
                            } else {
                                try {
                                    val userDoc = firestore.collection("users").document(vendorId).get().await()
                                    vendorName = userDoc.getString("name") ?: "Unknown Vendor"
                                    vendorNameCache[vendorId] = vendorName
                                } catch (e: Exception) { vendorName = "Unknown Vendor" }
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
                            vendorName = vendorName,
                            storeName = data["storeName"]?.toString() ?: "Unknown Store",
                            category = data["category"]?.toString() ?: "",
                            businessEmail = data["businessEmail"]?.toString() ?: "",
                            description = data["description"]?.toString() ?: "",
                            logoUrl = data["logoUrl"]?.toString() ?: "",
                            phoneNumber = data["phoneNumber"]?.toString() ?: "",
                            businessAddress = data["businessAddress"]?.toString() ?: "",
                            ntn = data["ntn"]?.toString() ?: "",
                            registrationFeePaid = (data["registrationFeePaid"] as? Number)?.toLong() ?: 0L,
                            paymentGateway = data["paymentGateway"]?.toString() ?: "",
                            status = data["status"]?.toString() ?: "pending",
                            isBlocked = data["isBlocked"] as? Boolean ?: false,
                            isDeactivated = data["isDeactivated"] as? Boolean ?: false,
                            timestamp = ts
                        )
                    }?.sortedByDescending { it.getSafeTimestamp() } ?: emptyList()
                    
                    val currentProcessing = _state.value.processingIds
                    allPending = allRequests.filter { it.getSafeStatus() == "pending" && !currentProcessing.contains(it.firestoreId) }
                    allApproved = allRequests.filter { it.getSafeStatus() == "approved" }
                    allRejected = allRequests.filter { it.getSafeStatus() == "rejected" }
                    
                    // Fixed: Apply filter separately to avoid nested state updates
                    applyFilter(isLoading = false)
                }
            }
    }

    private fun listenToProfile() {
        val userId = auth.currentUser?.uid ?: return
        profileListener?.remove()
        profileListener = firestore.collection("users").document(userId)
            .addSnapshotListener { snapshot, _ ->
                _state.update { it.copy(profileImageUrl = snapshot?.getString("profileImageUrl")) }
            }
    }

    fun onSearchQueryChange(query: String) {
        _state.update { it.copy(searchQuery = query) }
        applyFilter()
    }

    private fun applyFilter(isLoading: Boolean = _state.value.isLoading) {
        val query = _state.value.searchQuery.trim().lowercase()
        _state.update { currentState ->
            currentState.copy(
                pendingRequests = filterList(allPending, query),
                approvedStores = filterList(allApproved, query),
                rejectedStores = filterList(allRejected, query),
                isLoading = isLoading
            ) 
        }
    }

    // Advanced Search Engine: Checks Store Name, Vendor Name, Category, and Store ID
    private fun filterList(list: List<StoreRequest>, query: String): List<StoreRequest> {
        if (query.isEmpty()) return list
        return list.filter { request ->
            request.getSafeStoreName().lowercase().contains(query) || 
            request.getSafeVendorName().lowercase().contains(query) ||
            request.getSafeCategory().lowercase().contains(query) ||
            request.firestoreId.lowercase().contains(query)
        }
    }

    fun approveStore(request: StoreRequest) {
        val docId = request.firestoreId
        if (docId.isEmpty()) return
        _state.update { it.copy(processingIds = it.processingIds + docId) }

        viewModelScope.launch {
            try {
                val batch = firestore.batch()
                batch.update(firestore.collection("store_requests").document(docId), "status", "approved")
                val vendorId = request.getSafeVendorId()
                if (vendorId.isNotEmpty()) {
                    batch.update(firestore.collection("users").document(vendorId), "role", "vendor")
                }
                batch.commit().await()
                sendNotificationToVendor(vendorId, "Store Approved", "Your store '${request.getSafeStoreName()}' has been approved and is now live!")
                _uiEvent.emit("${request.getSafeStoreName()} approved!")
            } catch (e: Exception) {
                _uiEvent.emit("Error: ${e.message}")
            } finally {
                _state.update { it.copy(processingIds = it.processingIds - docId) }
            }
        }
    }

    fun rejectStore(request: StoreRequest) {
        val docId = request.firestoreId
        if (docId.isEmpty()) return
        _state.update { it.copy(processingIds = it.processingIds + docId) }

        viewModelScope.launch {
            try {
                // Update status to rejected and reset registration fee (refunded)
                val updates = mapOf(
                    "status" to "rejected",
                    "registrationFeePaid" to 0L
                )
                firestore.collection("store_requests").document(docId).update(updates).await()
                
                sendNotificationToVendor(request.userId, "Store Rejected", "Your KYC request for '${request.getSafeStoreName()}' was rejected by the Admin. Any registration fee paid has been refunded.")
                _uiEvent.emit("${request.getSafeStoreName()} rejected and fee refunded.")
            } catch (e: Exception) {
                _uiEvent.emit("Error: ${e.message}")
            } finally {
                _state.update { it.copy(processingIds = it.processingIds - docId) }
            }
        }
    }

    private fun sendNotificationToVendor(userId: String, title: String, description: String) {
        val notifId = firestore.collection("vendor_notifications").document().id
        val notification = Notification(id = notifId, userId = userId, title = title, description = description, type = "store", timestamp = System.currentTimeMillis())
        firestore.collection("vendor_notifications").document(notifId).set(notification)
    }

    override fun onCleared() {
        super.onCleared()
        storeListener?.remove()
        profileListener?.remove()
    }
}
