package com.superbazaar.admin.data.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class Product(
    @DocumentId
    val firestoreId: String = "",
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val price: Double = 0.0, // Active price
    val basePrice: Double = 0.0,
    val originalPrice: Double = 0.0, // Struck-through price
    val discountPercentage: Int = 0,
    val stock: Int = 0,
    val imageUrl: String = "",
    val category: String = "",
    val vendorId: String = "",
    val storeName: String = "",
    val averageRating: Double = 0.0,
    val isBlocked: Boolean = false,
    val createdAt: Long = 0L
) {
    fun getSafeName() = name.ifEmpty { "Unnamed Product" }
    fun getSafePrice() = "PKR ${price.toInt()}"
    fun getSafeOriginalPrice() = "PKR ${originalPrice.toInt()}"
    fun getSafeDescription() = description.ifEmpty { "No description available." }
    fun getProductId() = if (id.isNotEmpty()) id else firestoreId
}
