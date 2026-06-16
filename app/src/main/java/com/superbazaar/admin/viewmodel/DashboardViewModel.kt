package com.superbazaar.admin.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.superbazaar.admin.data.model.Notification
import com.superbazaar.admin.data.model.StoreRequest
import com.superbazaar.admin.data.remote.groq.GroqApiService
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
import kotlin.math.roundToInt

data class DashboardOrderSummary(
    val id: String,
    val customerName: String,
    val price: Double,
    val status: String,
    val timestamp: Long,
    val imageUrl: String? = null
)

data class DashboardState(
    val recentStoreActivity: List<StoreRequest> = emptyList(), // ALL recent activity
    val pendingRequestsCount: Int = 0,
    val recentOrders: List<DashboardOrderSummary> = emptyList(),
    val totalStoresCount: Int = 0, // Used for "Verified Storefronts"
    val totalUsersCount: Int = 0,
    val totalProductsCount: Int = 0,
    val totalRevenue: Double = 0.0,
    val usersGrowthPercent: String? = null,
    val storesGrowthPercent: String? = null,
    val isLoading: Boolean = true,
    val processingIds: Set<String> = emptySet(),
    val profileImageUrl: String? = null,
    val isProfileLoading: Boolean = false,
    val hasUnreadNotifications: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val groqApiService: GroqApiService
) : ViewModel() {
    
    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    private val _uiEvent = MutableSharedFlow<String>()
    val uiEvent: SharedFlow<String> = _uiEvent.asSharedFlow()

    private val groqAuthHeader = "Bearer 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"
    private val textModelName = "llama-3.1-8b-instant"

    private var storesListener: ListenerRegistration? = null
    private var usersListener: ListenerRegistration? = null
    private var ordersListener: ListenerRegistration? = null
    private var productsListener: ListenerRegistration? = null
    private var profileListener: ListenerRegistration? = null
    private var notificationsListener: ListenerRegistration? = null
    
    // Local cache to store vendor names to prevent excessive DB reads
    private val vendorNameCache = mutableMapOf<String, String>()

    init {
        fetchDashboardData()
        listenToProfile()
        listenForNotifications()
    }

    private fun listenForNotifications() {
        notificationsListener?.remove()
        notificationsListener = firestore.collection("admin_notifications")
            .whereEqualTo("isRead", false)
            .limit(1)
            .addSnapshotListener { snapshot, _ ->
                _state.update { it.copy(hasUnreadNotifications = (snapshot != null && !snapshot.isEmpty)) }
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

    private fun fetchDashboardData() {
        val now = System.currentTimeMillis()
        val sevenDaysAgo = now - (7 * 24 * 60 * 60 * 1000L)
        val fourteenDaysAgo = now - (14 * 24 * 60 * 60 * 1000L)
        
        storesListener?.remove()
        storesListener = firestore.collection("store_requests")
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                
                var approvedThisWeek = 0
                var approvedLastWeek = 0
                
                viewModelScope.launch {
                    val allRequests = snapshot?.documents?.mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        
                        var vendorName = data["vendorName"]?.toString() ?: ""
                        val vendorId = data["userId"]?.toString() ?: ""
                        
                        // FETCH VENDOR NAME IF MISSING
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

                        val req = StoreRequest(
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

                        if (req.getSafeStatus() == "approved") {
                            val sts = req.getSafeTimestamp()
                            if (sts > sevenDaysAgo) approvedThisWeek++
                            else if (sts in (fourteenDaysAgo + 1)..sevenDaysAgo) approvedLastWeek++
                        }
                        req
                    } ?: emptyList()
                    
                    val sortedRequests = allRequests.sortedByDescending { it.getSafeTimestamp() }
                    
                    _state.update { currentState ->
                        currentState.copy(
                            // Limit recent activity to 5 items to keep dashboard clean
                            recentStoreActivity = sortedRequests.take(5),
                            pendingRequestsCount = allRequests.count { it.getSafeStatus() == "pending" },
                            totalStoresCount = allRequests.count { it.getSafeStatus() == "approved" },
                            storesGrowthPercent = calculateGrowth(approvedThisWeek, approvedLastWeek),
                            isLoading = false // Instantly hides loading spinner
                        )
                    }
                }
            }

        usersListener?.remove()
        usersListener = firestore.collection("users")
            .whereEqualTo("role", "user") 
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                
                var usersThisWeek = 0
                var usersLastWeek = 0
                val docs = snapshot?.documents ?: emptyList()
                for (doc in docs) {
                    val ts = doc.getLong("timestamp") ?: 0L
                    if (ts > sevenDaysAgo) usersThisWeek++
                    else if (ts in (fourteenDaysAgo + 1)..sevenDaysAgo) usersLastWeek++
                }
                _state.update { it.copy(totalUsersCount = docs.size, usersGrowthPercent = calculateGrowth(usersThisWeek, usersLastWeek)) }
            }

        productsListener?.remove()
        productsListener = firestore.collection("products")
            .addSnapshotListener { snapshot, _ ->
                _state.update { it.copy(totalProductsCount = snapshot?.size() ?: 0) }
            }

        ordersListener?.remove()
        ordersListener = firestore.collection("orders")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                
                var revenue = 0.0
                val allOrders = snapshot?.documents?.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    
                    // Standard price lookup
                    val price = (data["totalAmount"] as? Number)?.toDouble()
                        ?: (data["totalPrice"] as? Number)?.toDouble()
                        ?: (data["amount"] as? Number)?.toDouble() ?: 0.0
                    
                    val status = (data["status"] as? String) ?: "processing"
                    if (status.lowercase() == "delivered") {
                        revenue += price
                    }
                    
                    val timestamp = when (val t = data["timestamp"]) {
                        is Long -> t
                        is com.google.firebase.Timestamp -> t.toDate().time
                        is Number -> t.toLong()
                        else -> System.currentTimeMillis()
                    }

                    // Extract image from first item for high-fidelity card
                    val items = (data["items"] as? List<Map<String, Any>> ?: data["cartItems"] as? List<Map<String, Any>>)
                    val firstImageUrl = items?.firstOrNull()?.let { 
                        it["imageUrl"] as? String ?: it["image"] as? String 
                    } ?: (data["imageUrl"] as? String ?: data["image"] as? String)
                    
                    DashboardOrderSummary(
                        id = doc.id,
                        customerName = (data["userName"] as? String) ?: (data["customerName"] as? String) ?: "Customer",
                        price = price,
                        status = status,
                        timestamp = timestamp,
                        imageUrl = firstImageUrl
                    )
                } ?: emptyList()

                _state.update { it.copy(recentOrders = allOrders.take(5), totalRevenue = revenue) }
            }
    }

    private fun calculateGrowth(current: Int, previous: Int): String? {
        if (current == 0) return null 
        if (previous == 0) return null
        val percent = (((current - previous).toDouble() / previous) * 100).roundToInt()
        return if (percent > 0) "+$percent%" else if (percent < 0) "$percent%" else null
    }

    fun approveStore(request: StoreRequest) {
        val docId = request.firestoreId
        if (docId.isEmpty()) return
        _state.update { it.copy(processingIds = it.processingIds + docId) }
        viewModelScope.launch {
            try {
                val vendorId = request.getSafeVendorId()
                val batch = firestore.batch()
                batch.update(firestore.collection("store_requests").document(docId), "status", "approved")
                if (vendorId.isNotEmpty()) {
                    batch.update(firestore.collection("users").document(vendorId), "role", "vendor")
                }
                batch.commit().await()
                sendNotificationToVendor(vendorId, "Store Approved", "'${request.getSafeStoreName()}' is now live on SuperBazaar!")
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
                
                sendNotificationToVendor(request.userId, "Store Rejected", "Your KYC request for '${request.getSafeStoreName()}' was rejected. Any registration fee paid has been refunded.")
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

    fun onProfileImageSelected(imageUri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(isProfileLoading = true) }
            try {
                val newUrl = ImageUploader.uploadImageToCloudinary(imageUri)
                if (newUrl != null) {
                    auth.currentUser?.uid?.let { uid ->
                        firestore.collection("users").document(uid).update("profileImageUrl", newUrl).await()
                        _state.update { it.copy(profileImageUrl = newUrl) }
                    }
                }
            } catch (e: Exception) {
                _uiEvent.emit("Profile update failed.")
            } finally {
                _state.update { it.copy(isProfileLoading = false) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        storesListener?.remove()
        usersListener?.remove()
        ordersListener?.remove()
        productsListener?.remove()
        profileListener?.remove()
        notificationsListener?.remove()
    }
}
