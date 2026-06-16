package com.superbazaar.admin.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.FirebaseAuth
import com.superbazaar.admin.data.remote.groq.GroqApiService
import com.superbazaar.admin.data.remote.groq.GroqChatRequest
import com.superbazaar.admin.data.remote.groq.GroqMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class OrderDetail(
    val id: String = "",
    val storeName: String = "",
    val storeId: String = "",
    val vendorId: String = "",
    val customerName: String = "",
    val customerEmail: String = "",
    val customerPhone: String = "",
    val shippingAddress: String = "",
    val timestamp: Long = 0L,
    val status: String = "processing",
    val items: List<OrderItemDetail> = emptyList(),
    val vendorGroups: Map<String, List<OrderItemDetail>> = emptyMap(),
    val vendorNames: Map<String, String> = emptyMap(),
    val totalPrice: Double = 0.0,   // Raw totalAmount from Firestore — never recalculated
    val subtotal: Double = 0.0,     // Sum of (item.price * item.quantity)
    val paymentMethod: String = "COD",
    val aiInsight: String = ""
) {
    val date: String
        get() = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault()).format(Date(timestamp))

    // Commission is always 3% of the item subtotal only
    val adminCommission: Double get() = subtotal * 0.03
}

data class OrderItemDetail(
    val name: String = "",
    val price: Double = 0.0,
    val quantity: Int = 0,
    val imageUrl: String? = null,
    val vendorId: String = "",
    val storeName: String = ""
)

data class OrderDetailState(
    val order: OrderDetail? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val profileImageUrl: String? = null
)

@HiltViewModel
class OrderDetailViewModel @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val groqApiService: GroqApiService
) : ViewModel() {

    private val _state = MutableStateFlow(OrderDetailState())
    val state: StateFlow<OrderDetailState> = _state.asStateFlow()

    private val _uiEvent = MutableSharedFlow<String>()
    val uiEvent: SharedFlow<String> = _uiEvent.asSharedFlow()

    private val groqAuthHeader = "Bearer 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"
    private val textModelName = "llama-3.1-8b-instant"

    fun fetchOrderDetail(orderId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val doc = firestore.collection("orders").document(orderId).get().await()
                if (!doc.exists()) {
                    _state.update { it.copy(error = "Order Record Not Found", isLoading = false) }
                    return@launch
                }

                val data = doc.data ?: throw Exception("Empty document")

                // ── 1. Build Item List ────────────────────────────────────────────────
                val rawItems = data["items"] as? List<Map<String, Any>>
                    ?: data["cartItems"] as? List<Map<String, Any>>

                val items: List<OrderItemDetail> = if (!rawItems.isNullOrEmpty()) {
                    rawItems.map { item ->
                        OrderItemDetail(
                            name      = (item["name"] as? String)
                                ?: (item["title"] as? String) ?: "Product",
                            price     = (item["price"] as? Number)?.toDouble() ?: 0.0,
                            quantity  = (item["quantity"] as? Number)?.toInt() ?: 1,
                            imageUrl  = item["imageUrl"] as? String ?: item["image"] as? String,
                            vendorId  = (item["vendorId"] as? String)
                                ?: (item["storeId"] as? String)
                                ?: (data["vendorId"] as? String) ?: "",
                            storeName = (item["storeName"] as? String)
                                ?: (data["storeName"] as? String) ?: ""
                        )
                    }
                } else {
                    // Fallback: order stored as a single root-level product
                    listOf(
                        OrderItemDetail(
                            name      = (data["title"] as? String)
                                ?: (data["name"] as? String) ?: "Product",
                            price     = (data["price"] as? Number)?.toDouble() ?: 0.0,
                            quantity  = (data["quantity"] as? Number)?.toInt() ?: 1,
                            imageUrl  = data["imageUrl"] as? String ?: data["image"] as? String,
                            vendorId  = (data["vendorId"] as? String)
                                ?: (data["storeId"] as? String) ?: "",
                            storeName = (data["storeName"] as? String) ?: ""
                        )
                    )
                }

                // ── 2. Financial Calculations ─────────────────────────────────────────
                // totalPrice  = raw totalAmount stored in Firestore (never touch it)
                // subtotal    = sum of item prices × quantities (what commission is based on)
                val totalPrice = (data["totalAmount"] as? Number)?.toDouble()
                    ?: (data["totalPrice"] as? Number)?.toDouble()
                    ?: items.sumOf { it.price * it.quantity }

                val subtotal = items.sumOf { it.price * it.quantity }

                // ── 3. Group by Vendor & Resolve Real Store Names ─────────────────────
                //
                // FIX: store_requests documents use a "userId" field that equals the
                //      vendor's UID.  We must QUERY by userId, not fetch by document ID.
                //
                val vendorGroups = items.groupBy { it.vendorId }
                val vendorNames  = mutableMapOf<String, String>()

                vendorGroups.keys.forEach { vId ->
                    if (vId.isBlank()) {
                        vendorNames[vId] = "Marketplace Shop"
                        return@forEach
                    }

                    var resolvedName: String? = null

                    // Step A: query store_requests where userId == vId
                    try {
                        val storeQuery = firestore.collection("store_requests")
                            .whereEqualTo("userId", vId)
                            .limit(1)
                            .get()
                            .await()

                        resolvedName = storeQuery.documents
                            .firstOrNull()
                            ?.getString("storeName")
                            ?.takeIf { it.isNotBlank() }
                    } catch (e: Exception) {
                        Log.w("OrderDetailVM", "store_requests query failed for $vId", e)
                    }

                    // Step B: fallback → users collection, same UID as document ID
                    if (resolvedName.isNullOrBlank()) {
                        try {
                            val userDoc = firestore.collection("users")
                                .document(vId)
                                .get()
                                .await()

                            resolvedName = userDoc.getString("storeName")
                                ?.takeIf { it.isNotBlank() }
                                ?: userDoc.getString("name")
                                    ?.takeIf { it.isNotBlank() }
                        } catch (e: Exception) {
                            Log.w("OrderDetailVM", "users lookup failed for $vId", e)
                        }
                    }

                    vendorNames[vId] = resolvedName ?: "Marketplace Shop"
                }

                val mainVendorId = (data["vendorId"] as? String)
                    ?: (data["storeId"] as? String) ?: ""
                val mainStoreName = vendorNames[mainVendorId] ?: "Marketplace Shop"

                val order = OrderDetail(
                    id             = doc.id,
                    storeName      = mainStoreName,
                    storeId        = (data["storeId"] as? String) ?: "",
                    vendorId       = mainVendorId,
                    customerName   = (data["userName"] as? String)
                        ?: (data["customerName"] as? String) ?: "Customer",
                    customerEmail  = (data["userEmail"] as? String)
                        ?: (data["customerEmail"] as? String) ?: "",
                    customerPhone  = (data["userPhone"] as? String)
                        ?: (data["customerPhone"] as? String) ?: "",
                    shippingAddress = (data["shippingAddress"] as? String)
                        ?: (data["address"] as? String) ?: "No address",
                    timestamp      = extractTimestamp(data),
                    status         = (data["status"] as? String) ?: "processing",
                    items          = items,
                    vendorGroups   = vendorGroups,
                    vendorNames    = vendorNames,
                    totalPrice     = totalPrice,
                    subtotal       = subtotal,
                    paymentMethod  = (data["paymentMethod"] as? Map<String, Any>)
                        ?.get("name")?.toString() ?: "COD"
                )

                _state.update { it.copy(order = order, isLoading = false) }
                generateAiInsight(order)

            } catch (e: Exception) {
                Log.e("OrderDetailVM", "fetchOrderDetail failed", e)
                _state.update { it.copy(error = e.message, isLoading = false) }
            }
        }
    }

    private fun extractTimestamp(order: Map<String, Any>): Long {
        val timestamp = order["timestamp"]
        return when (timestamp) {
            is com.google.firebase.Timestamp -> timestamp.toDate().time
            is Number -> timestamp.toLong()
            else -> System.currentTimeMillis()
        }
    }

    private fun generateAiInsight(order: OrderDetail) {
        viewModelScope.launch {
            try {
                // Commission = 3% of item subtotal only (correct)
                val commission    = order.subtotal * 0.03
                val marginPercent = if (order.subtotal > 0) (commission / order.subtotal) * 100 else 0.0

                val prompt = """
                    Admin Intelligence Audit:
                    - Transaction ID   : ${order.id}
                    - Order Total      : PKR ${String.format(Locale.US, "%.0f", order.totalPrice)}
                    - Item Subtotal    : PKR ${String.format(Locale.US, "%.0f", order.subtotal)}
                    - Units            : ${order.items.size} line items from ${order.vendorNames.size} vendor(s)
                    - Admin Commission : 3% of item subtotal = PKR ${String.format(Locale.US, "%.0f", commission)}
                    - Platform Margin  : ${String.format(Locale.US, "%.1f", marginPercent)}% of item subtotal

                    Provide a sharp, 1-sentence "Silicon Valley standard" mathematical and tactical insight
                    about the profitability or fulfillment risk of this specific order.
                    Focus on the numbers and operational velocity. No fluff.
                """.trimIndent()

                val request = GroqChatRequest(
                    model    = textModelName,
                    messages = listOf(
                        GroqMessage(
                            role    = "system",
                            content = "You are Aura, an elite marketplace operations strategist. " +
                                    "You provide data-driven, mathematical insights for enterprise administrators."
                        ),
                        GroqMessage(role = "user", content = prompt)
                    )
                )

                val response = groqApiService.getChatCompletion(groqAuthHeader, request)
                if (response.isSuccessful) {
                    val insight = response.body()?.choices?.firstOrNull()?.message?.content
                    if (!insight.isNullOrBlank()) {
                        _state.update { it.copy(order = it.order?.copy(aiInsight = insight)) }
                    }
                }
            } catch (e: Exception) {
                Log.e("OrderDetailVM", "AI Insight generation failed", e)
            }
        }
    }

    fun overrideStatus(newStatus: String) {
        val orderId = _state.value.order?.id ?: return
        viewModelScope.launch {
            try {
                firestore.collection("orders").document(orderId)
                    .update("status", newStatus)
                    .await()
                _state.update { it.copy(order = it.order?.copy(status = newStatus)) }
                _uiEvent.emit("Administrative status override: $newStatus")
            } catch (e: Exception) {
                _uiEvent.emit("Override failed")
            }
        }
    }
}