package com.superbazaar.admin.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.superbazaar.admin.data.model.Notification
import com.superbazaar.admin.data.model.Product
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
import javax.inject.Inject

data class VendorItemsState(
    val items: List<Product> = emptyList(),
    val isLoading: Boolean = false,
    val processingIds: Set<String> = emptySet(),
    val error: String? = null,
    val vendorName: String = ""
)

@HiltViewModel
class VendorItemsViewModel @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val repository: AdminRepository
) : ViewModel() {

    private val _state = MutableStateFlow(VendorItemsState())
    val state: StateFlow<VendorItemsState> = _state.asStateFlow()

    private val _uiEvent = MutableSharedFlow<String>()
    val uiEvent: SharedFlow<String> = _uiEvent.asSharedFlow()

    private var itemsListener: ListenerRegistration? = null

    fun loadVendorItems(vendorId: String, vendorName: String) {
        _state.update { it.copy(isLoading = true, vendorName = vendorName) }
        itemsListener?.remove()
        itemsListener = firestore.collection("products")
            .whereEqualTo("vendorId", vendorId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _state.update { it.copy(error = error.message, isLoading = false) }
                    return@addSnapshotListener
                }

                val products = snapshot?.documents?.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    Product(
                        firestoreId = doc.id,
                        id = data["id"]?.toString() ?: "",
                        name = data["name"]?.toString() ?: "",
                        description = data["description"]?.toString() ?: "",
                        price = (data["price"] as? Number)?.toDouble() ?: 0.0,
                        basePrice = (data["basePrice"] as? Number)?.toDouble() ?: 0.0,
                        originalPrice = (data["originalPrice"] as? Number)?.toDouble() ?: 0.0,
                        discountPercentage = (data["discountPercentage"] as? Number)?.toInt() ?: 0,
                        stock = (data["stock"] as? Number)?.toInt() ?: 0,
                        imageUrl = data["imageUrl"]?.toString() ?: "",
                        category = data["category"]?.toString() ?: "",
                        vendorId = data["vendorId"]?.toString() ?: "",
                        storeName = data["storeName"]?.toString() ?: "",
                        averageRating = (data["averageRating"] as? Number)?.toDouble() ?: 0.0,
                        isBlocked = data["isBlocked"] as? Boolean ?: false,
                        createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L
                    )
                } ?: emptyList()

                _state.update { it.copy(items = products, isLoading = false) }
            }
    }

    fun toggleBlockItem(product: Product, isBlocked: Boolean) {
        val productId = product.getProductId()
        _state.update { it.copy(processingIds = it.processingIds + productId) }
        viewModelScope.launch {
            try {
                repository.toggleItemBlockStatus(productId, isBlocked)
                
                if (isBlocked && product.vendorId.isNotEmpty()) {
                    val notifId = firestore.collection("vendor_notifications").document().id
                    val notification = Notification(
                        id = notifId,
                        userId = product.vendorId,
                        title = "Item Restricted",
                        description = "Your item '${product.getSafeName()}' has been restricted by Admin and is no longer visible to consumers.",
                        type = "product",
                        timestamp = System.currentTimeMillis()
                    )
                    repository.sendVendorNotification(notification)
                }

                _uiEvent.emit("${product.getSafeName()} ${if (isBlocked) "blocked" else "unblocked"}")
            } catch (e: Exception) {
                _uiEvent.emit("Failed: ${e.message}")
            } finally {
                _state.update { it.copy(processingIds = it.processingIds - productId) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        itemsListener?.remove()
    }
}
