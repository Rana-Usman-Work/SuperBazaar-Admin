package com.superbazaar.admin.data.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class StoreRequest(
    @DocumentId
    val firestoreId: String = "",
    val userId: String = "",
    val vendorName: String = "",
    val storeName: String = "",
    val category: String = "",
    val businessEmail: String = "",
    val description: String = "",
    val logoUrl: String = "",
    val phoneNumber: String = "",
    val businessAddress: String = "",
    val ntn: String = "",
    val registrationFeePaid: Long = 0L,
    val paymentGateway: String = "",
    val status: String = "pending",
    val isBlocked: Boolean = false,
    val isDeactivated: Boolean = false,
    val timestamp: Long = 0L 
) {
    fun getSafeStatus(): String = status.trim().lowercase()
    fun getSafeStoreName(): String = storeName.ifEmpty { "Unknown Store" }
    fun getSafeCategory(): String = category.ifEmpty { "General" }
    fun getSafeVendorId(): String = userId
    fun getSafeVendorName(): String = vendorName.ifEmpty { "Unknown Vendor" }
    fun getSafeVendorEmail(): String = businessEmail.ifEmpty { "No Email" }
    fun getSafeId(): String = firestoreId
    fun getSafeTimestamp(): Long = timestamp
}
