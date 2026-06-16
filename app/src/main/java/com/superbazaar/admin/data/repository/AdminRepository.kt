package com.superbazaar.admin.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.superbazaar.admin.data.model.Notification
import com.superbazaar.admin.data.model.StoreRequest
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdminRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    fun getStoreRequestsCollection() = firestore.collection("store_requests")
    fun getUsersCollection() = firestore.collection("users")
    fun getOrdersCollection() = firestore.collection("orders")

    suspend fun getPendingStoreRequests() = firestore.collection("store_requests")
        .whereEqualTo("status", "pending")
        .get().await()

    suspend fun updateStoreStatus(docId: String, status: String) {
        firestore.collection("store_requests").document(docId)
            .update("status", status).await()
    }

    suspend fun toggleStoreBlockStatus(storeId: String, vendorId: String, isBlocked: Boolean) {
        val batch = firestore.batch()
        batch.update(firestore.collection("store_requests").document(storeId), "isBlocked", isBlocked)
        if (vendorId.isNotEmpty()) {
            batch.update(firestore.collection("users").document(vendorId), "isBlocked", isBlocked)
            
            // Block all items of this vendor
            val items = firestore.collection("products")
                .whereEqualTo("vendorId", vendorId)
                .get().await()
            
            for (doc in items.documents) {
                batch.update(doc.reference, "isBlocked", isBlocked)
            }
        }
        batch.commit().await()
    }

    suspend fun getVendorItems(vendorId: String) = firestore.collection("products")
        .whereEqualTo("vendorId", vendorId)
        .get().await()

    suspend fun toggleItemBlockStatus(productId: String, isBlocked: Boolean) {
        firestore.collection("products").document(productId)
            .update("isBlocked", isBlocked).await()
    }

    suspend fun updateUserRole(userId: String, role: String) {
        firestore.collection("users").document(userId)
            .update("role", role).await()
    }

    // ENTERPRISE ROUTING FIX: Separated admin and vendor notifications
    suspend fun sendVendorNotification(notification: Notification) {
        firestore.collection("vendor_notifications").document(notification.id).set(notification).await()
    }

    suspend fun sendAdminNotification(notification: Notification) {
        firestore.collection("admin_notifications").document(notification.id).set(notification).await()
    }
}
