package com.superbazaar.admin.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.superbazaar.admin.data.remote.groq.GroqApiService
import com.superbazaar.admin.data.remote.groq.GroqChatRequest
import com.superbazaar.admin.data.remote.groq.GroqMessage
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
import java.util.Locale
import javax.inject.Inject

data class MonitorOrder(
    val id: String,
    val orderNumber: String,
    val storeName: String,
    val vendorId: String,
    val itemImages: List<String>,
    val itemCount: Int,
    val totalPrice: Double,
    val status: String,
    val timestamp: Long
)

data class OrderMonitorState(
    val allOrders: List<MonitorOrder> = emptyList(),
    val filteredOrders: List<MonitorOrder> = emptyList(),
    val searchQuery: String = "",
    val statusFilter: String = "All",
    val isLoading: Boolean = false,
    val aiInsight: String = "Monitoring real-time transactions."
)

@HiltViewModel
class OrderMonitorViewModel @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val groqApiService: GroqApiService
) : ViewModel() {

    private val _state = MutableStateFlow(OrderMonitorState())
    val state: StateFlow<OrderMonitorState> = _state.asStateFlow()

    private val _uiEvent = MutableSharedFlow<String>()
    val uiEvent: SharedFlow<String> = _uiEvent.asSharedFlow()

    private var ordersListener: ListenerRegistration? = null

    // ── Store directory ───────────────────────────────────────────────────────
    // Maps vendorId (UID) → storeName.
    // Built once by querying store_requests with whereEqualTo("userId", uid),
    // then kept warm via a snapshot listener.
    //
    // FIX: store_requests documents are NOT keyed by vendorId.
    //      They have a "userId" field equal to the vendor's UID.
    //      We must build the directory by reading ALL store_requests docs and
    //      indexing them by their "userId" field value.
    //
    private val storeDirectory = mutableMapOf<String, String>() // uid → storeName
    private var storesListener: ListenerRegistration? = null
    private var rawOrders: List<Map<String, Any>> = emptyList()

    init {
        fetchRealTimeData()
    }

    private fun fetchRealTimeData() {
        _state.update { it.copy(isLoading = true) }

        // 1. Build store directory: index store_requests by their "userId" field
        storesListener?.remove()
        storesListener = firestore.collection("store_requests")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("OrderMonitorVM", "store_requests listener error", error)
                    return@addSnapshotListener
                }
                snapshot?.documents?.forEach { doc ->
                    val uid       = doc.getString("userId") ?: return@forEach
                    val storeName = doc.getString("storeName")?.takeIf { it.isNotBlank() }
                        ?: return@forEach
                    storeDirectory[uid] = storeName
                }
                processOrders() // re-process so new names appear immediately
            }

        // 2. Real-time orders listener
        ordersListener?.remove()
        ordersListener = firestore.collection("orders")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("OrderMonitorVM", "orders listener error", error)
                    _state.update { it.copy(isLoading = false) }
                    return@addSnapshotListener
                }
                rawOrders = snapshot?.documents?.mapNotNull { doc ->
                    val data = doc.data?.toMutableMap() ?: return@mapNotNull null
                    data["docId"] = doc.id
                    data
                } ?: emptyList()
                processOrders()
            }
    }

    private fun processOrders() {
        val parsedOrders = rawOrders.map { data ->
            val orderId     = data["docId"]?.toString() ?: ""
            val orderNumber = data["orderNumber"]?.toString()
                ?: orderId.takeLast(8).uppercase()
            val rawVendorId = data["vendorId"]?.toString()
                ?: data["storeId"]?.toString() ?: ""

            val itemsList  = data["items"] as? List<Map<String, Any>>
                ?: data["cartItems"] as? List<Map<String, Any>>
                ?: emptyList()

            // If root vendorId is missing, try extracting from the first item
            val vendorId = rawVendorId.ifBlank {
                itemsList.firstOrNull()?.let {
                    it["vendorId"]?.toString() ?: it["storeId"]?.toString()
                } ?: ""
            }

            // Look up real store name from directory (keyed by userId/uid)
            val realStoreName = storeDirectory[vendorId]
                ?: data["storeName"]?.toString()?.takeIf { it.isNotBlank() }
                ?: "Marketplace Shop"
            val itemCount  = itemsList.sumOf { (it["quantity"] as? Number)?.toInt() ?: 1 }
                .takeIf { it > 0 }
                ?: (data["quantity"] as? Number)?.toInt() ?: 1
            val itemImages = itemsList.mapNotNull {
                it["imageUrl"]?.toString() ?: it["image"]?.toString()
            }

            // Use raw Firestore total — never add/subtract anything
            val totalPrice = (data["totalAmount"] as? Number)?.toDouble()
                ?: (data["totalPrice"] as? Number)?.toDouble() ?: 0.0

            val status    = data["status"]?.toString() ?: "processing"
            val timestamp = when (val t = data["timestamp"]) {
                is com.google.firebase.Timestamp -> t.toDate().time
                is Number -> t.toLong()
                else -> 0L
            }

            MonitorOrder(
                id          = orderId,
                orderNumber = orderNumber,
                storeName   = realStoreName,
                vendorId    = vendorId,
                itemImages  = itemImages,
                itemCount   = itemCount,
                totalPrice  = totalPrice,
                status      = status,
                timestamp   = timestamp
            )
        }.sortedByDescending { it.timestamp }

        _state.update {
            it.copy(allOrders = parsedOrders, isLoading = false)
        }
        applyFilters()
        generateAIInsight(parsedOrders)
    }

    private fun generateAIInsight(orders: List<MonitorOrder>) {
        if (orders.isEmpty()) return
        viewModelScope.launch {
            try {
                val totalVolume = orders.sumOf { it.totalPrice }
                val pendingCount = orders.count { it.status.lowercase() in listOf("pending", "processing") }
                val completedCount = orders.count { it.status.lowercase() == "delivered" }

                val prompt = """
                    Marketplace Intelligence Directive:
                    - Active Feed: ${orders.size} shipments
                    - Liquidity Velocity: PKR ${String.format(Locale.US, "%,.0f", totalVolume)} gross flow
                    - Operational Latency: $pendingCount orders awaiting fulfillment
                    - Completion Throughput: $completedCount orders finalized
                    
                    Generate a high-impact, elite strategic analysis for the Platform Admin. 
                    Use sophisticated terminology (e.g. 'capital efficiency', 'logistical throughput', 'fulfillment velocity').
                    Exactly one concise, professional sentence. No symbols.
                """.trimIndent()

                val groqAuthHeader = "Bearer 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"
                val textModelName = "llama-3.1-8b-instant"

                val request = GroqChatRequest(
                    model = textModelName,
                    messages = listOf(
                        GroqMessage(role = "system", content = "You are Aura, an elite marketplace strategist. You provide high-level, data-driven intelligence."),
                        GroqMessage(role = "user", content = prompt)
                    )
                )

                val response = groqApiService.getChatCompletion(groqAuthHeader, request)
                if (response.isSuccessful) {
                    val insight = response.body()?.choices?.firstOrNull()?.message?.content
                    if (!insight.isNullOrBlank()) _state.update { it.copy(aiInsight = insight) }
                }
            } catch (e: Exception) {}
        }
    }

    // ── Filters ───────────────────────────────────────────────────────────────

    fun onSearchQueryChange(query: String) {
        _state.update { it.copy(searchQuery = query) }
        applyFilters()
    }

    fun setStatusFilter(status: String) {
        _state.update { it.copy(statusFilter = status) }
        applyFilters()
    }

    private fun applyFilters() {
        val current = _state.value
        var filtered = current.allOrders

        if (current.statusFilter != "All") {
            filtered = filtered.filter {
                it.status.equals(current.statusFilter, ignoreCase = true)
            }
        }
        if (current.searchQuery.isNotBlank()) {
            filtered = filtered.filter {
                it.storeName.contains(current.searchQuery, ignoreCase = true) ||
                        it.orderNumber.contains(current.searchQuery, ignoreCase = true) ||
                        it.id.contains(current.searchQuery, ignoreCase = true)
            }
        }

        _state.update { it.copy(filteredOrders = filtered) }
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    override fun onCleared() {
        super.onCleared()
        ordersListener?.remove()
        storesListener?.remove()
    }
}