package com.superbazaar.admin.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.auth.FirebaseAuth
import com.superbazaar.admin.data.model.Notification
import com.superbazaar.admin.data.model.StoreRequest
import com.superbazaar.admin.utils.ImageUploader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

data class NotificationState(
    val notifications: List<Notification> = emptyList(),
    val filteredNotifications: List<Notification> = emptyList(),
    val searchQuery: String = "",
    val selectedTab: String = "All",
    val isLoading: Boolean = false,
    val hasUnread: Boolean = false,
    val profileImageUrl: String? = null,
    val isProfileLoading: Boolean = false
)

@HiltViewModel
class NotificationViewModel @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : ViewModel() {

    private val _state = MutableStateFlow(NotificationState())
    val state: StateFlow<NotificationState> = _state.asStateFlow()
    
    private var isInitialLoad = true
    private var notificationsListener: ListenerRegistration? = null
    private var storeRequestsListener: ListenerRegistration? = null
    private var profileListener: ListenerRegistration? = null

    init {
        fetchNotifications()
        watchForNewStoreRequests()
        listenToProfile()
    }

    private fun listenToProfile() {
        val userId = auth.currentUser?.uid ?: return
        profileListener?.remove()
        profileListener = firestore.collection("users").document(userId)
            .addSnapshotListener { snapshot, _ ->
                _state.update { it.copy(profileImageUrl = snapshot?.getString("profileImageUrl")) }
            }
    }

    private fun fetchNotifications() {
        _state.update { it.copy(isLoading = true) }
        notificationsListener?.remove()
        
        notificationsListener = firestore.collection("admin_notifications")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("NotificationVM", "Error fetching notifications: ${error.message}")
                    _state.update { it.copy(isLoading = false) }
                    return@addSnapshotListener
                }
                
                val list = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        Notification(
                            id = doc.id,
                            userId = doc.getString("userId") ?: "",
                            title = doc.getString("title") ?: "",
                            description = doc.getString("description") ?: "",
                            type = doc.getString("type") ?: "system",
                            timestamp = (doc.get("timestamp") as? Number)?.toLong() ?: System.currentTimeMillis(),
                            isRead = doc.getBoolean("isRead") ?: false,
                            priority = doc.getString("priority") ?: "normal"
                        )
                    } catch (e: Exception) {
                        Log.e("NotificationVM", "Conversion error for doc ${doc.id}: ${e.message}")
                        null
                    }
                }?.distinctBy { it.id } ?: emptyList()

                val unread = list.any { !it.isRead }

                _state.update { currentState ->
                    currentState.copy(
                        notifications = list,
                        filteredNotifications = filterData(list, currentState.searchQuery, currentState.selectedTab),
                        isLoading = false,
                        hasUnread = unread
                    )
                }
            }
    }

    fun onSearchQueryChange(query: String) {
        _state.update { currentState ->
            currentState.copy(
                searchQuery = query,
                filteredNotifications = filterData(currentState.notifications, query, currentState.selectedTab)
            )
        }
    }

    fun onTabSelected(tab: String) {
        _state.update { currentState ->
            currentState.copy(
                selectedTab = tab,
                filteredNotifications = filterData(currentState.notifications, currentState.searchQuery, tab)
            )
        }
    }

    private fun filterData(list: List<Notification>, query: String, tab: String): List<Notification> {
        var baseList = list

        if (tab != "All") {
            val targetedType = when (tab) {
                "Stores" -> "store"
                "Orders" -> "order"
                "System" -> "system"
                else -> tab.lowercase()
            }
            baseList = baseList.filter { it.type.lowercase() == targetedType }
        }

        if (query.isBlank()) return baseList
        return baseList.filter {
            it.title.contains(query, ignoreCase = true) ||
            it.description.contains(query, ignoreCase = true)
        }
    }

    private fun watchForNewStoreRequests() {
        storeRequestsListener?.remove()
        storeRequestsListener = firestore.collection("store_requests")
            .whereEqualTo("status", "pending")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                if (isInitialLoad) {
                    isInitialLoad = false
                    return@addSnapshotListener
                }

                for (change in snapshot.documentChanges) {
                    if (change.type == DocumentChange.Type.ADDED) {
                        val doc = change.document
                        val data = doc.data
                        val request = try {
                            val ts = when (val t = data["timestamp"]) {
                                is com.google.firebase.Timestamp -> t.toDate().time
                                is Number -> t.toLong()
                                else -> 0L
                            }
                            StoreRequest(
                                firestoreId = doc.id,
                                userId = data["userId"]?.toString() ?: "",
                                vendorName = data["vendorName"]?.toString() ?: "",
                                storeName = data["storeName"]?.toString() ?: "Unknown Store",
                                category = data["category"]?.toString() ?: "",
                                registrationFeePaid = (data["registrationFeePaid"] as? Number)?.toLong() ?: 0L,
                                status = data["status"]?.toString() ?: "pending",
                                timestamp = ts
                            )
                        } catch (e: Exception) { null }
                        if (request != null) {
                            generateNewRequestNotification(request)
                        }
                    }
                }
            }
    }

    private fun generateNewRequestNotification(request: StoreRequest) {
        val safeId = request.getSafeId()
        if (safeId.isEmpty()) return
        val notifId = "new_request_$safeId"

        val notification = Notification(
            id = notifId,
            title = "New KYC Verification Required",
            description = "${request.getSafeVendorName()} submitted '${request.getSafeStoreName()}' for manual approval.",
            type = "store",
            timestamp = System.currentTimeMillis(),
            isRead = false
        )
        
        firestore.collection("admin_notifications").document(notifId).set(notification)
            .addOnFailureListener { e ->
                Log.e("NotificationVM", "Failed to generate notification: ${e.message}")
            }
    }

    fun markAsRead(notificationId: String) {
        viewModelScope.launch {
            try {
                firestore.collection("admin_notifications").document(notificationId)
                    .update("isRead", true).await()
            } catch (e: Exception) {
                Log.e("NotificationVM", "Failed to mark as read: ${e.message}")
            }
        }
    }

    fun markAllAsRead() {
        viewModelScope.launch {
            try {
                val unread = _state.value.notifications.filter { !it.isRead }
                if (unread.isEmpty()) return@launch

                val batch = firestore.batch()
                unread.forEach { notification ->
                    val ref = firestore.collection("admin_notifications").document(notification.id)
                    batch.update(ref, "isRead", true)
                }
                batch.commit().await()
            } catch (e: Exception) {
                Log.e("NotificationVM", "Failed to mark all as read: ${e.message}")
            }
        }
    }

    fun onProfileImageSelected(imageUri: Uri) {
        val userId = auth.currentUser?.uid ?: return

        viewModelScope.launch {
            _state.update { it.copy(isProfileLoading = true) }
            try {
                val uploadedUrl = ImageUploader.uploadImageToCloudinary(imageUri)
                if (uploadedUrl.isNullOrBlank()) return@launch

                firestore.collection("users").document(userId)
                    .update("profileImageUrl", uploadedUrl)
                    .await()

                _state.update { it.copy(profileImageUrl = uploadedUrl) }
            } catch (e: Exception) {
                Log.e("NotificationVM", "Profile update failed: ${e.message}")
            } finally {
                _state.update { it.copy(isProfileLoading = false) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        notificationsListener?.remove()
        storeRequestsListener?.remove()
        profileListener?.remove()
    }
}
