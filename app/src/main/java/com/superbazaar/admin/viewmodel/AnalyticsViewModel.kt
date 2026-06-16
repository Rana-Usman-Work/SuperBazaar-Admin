package com.superbazaar.admin.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.superbazaar.admin.data.remote.groq.GroqApiService
import com.superbazaar.admin.data.remote.groq.GroqChatRequest
import com.superbazaar.admin.data.remote.groq.GroqMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.*
import javax.inject.Inject

data class StorePerformanceData(
    val id: String = "",
    val name: String,
    val progress: Float,
    val revenueValue: Double,
    val formattedValue: String,
    val rank: String,
    val imageUrl: String? = null
)

enum class GraphType { Line, Bar }

data class AnalyticsState(
    val grossRevenue: Double = 0.0,
    val platformCommission: Double = 0.0,
    val kycRevenue: Double = 0.0,
    val netAdminProfit: Double = 0.0,
    val topStores: List<StorePerformanceData> = emptyList(),
    val activityData: List<Float> = emptyList(),
    val graphType: GraphType = GraphType.Line,
    val aiInsight: String = "Analyzing financial streams...",
    val isLoading: Boolean = false,
    val profileImageUrl: String? = null,
    val isProfileLoading: Boolean = false,
    val selectedFilter: String = "Last 7 Days",
    val specificDate: Long? = null
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val groqApiService: GroqApiService
) : ViewModel() {

    private val _state = MutableStateFlow(AnalyticsState())
    val state: StateFlow<AnalyticsState> = _state.asStateFlow()

    private val _uiEvent = MutableSharedFlow<String>()
    val uiEvent: SharedFlow<String> = _uiEvent.asSharedFlow()

    private val groqAuthHeader = "Bearer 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"
    private val textModelName = "llama-3.1-8b-instant"

    private var storesListener: ListenerRegistration? = null
    private var requestsListener: ListenerRegistration? = null
    private var ordersListener: ListenerRegistration? = null
    private var profileListener: ListenerRegistration? = null
    
    private var allOrders: List<Map<String, Any>> = emptyList()
    private var allVendors: List<Map<String, Any>> = emptyList()
    private var allStoreRequests: List<Map<String, Any>> = emptyList()
    
    // Final Directory: vendorId -> Pair(Store Name, Image URL)
    private val masterStoreDirectory = mutableMapOf<String, Pair<String, String?>>() 

    init {
        fetchRealTimeStats()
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

    fun setGraphType(type: GraphType) {
        _state.update { it.copy(graphType = type) }
    }

    private fun fetchRealTimeStats() {
        _state.update { it.copy(isLoading = true) }

        // 1. Monitor users
        storesListener?.remove()
        storesListener = firestore.collection("users")
            .addSnapshotListener { snapshot, _ ->
                allVendors = snapshot?.documents?.mapNotNull { it.data } ?: emptyList()
                recalculateData()
            }

        // 2. Monitor store requests
        requestsListener?.remove()
        requestsListener = firestore.collection("store_requests")
            .addSnapshotListener { snapshot, _ ->
                allStoreRequests = snapshot?.documents?.mapNotNull { it.data } ?: emptyList()
                recalculateData()
            }

        // 3. Monitor orders
        ordersListener?.remove()
        ordersListener = firestore.collection("orders")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _state.update { it.copy(isLoading = false) }
                    return@addSnapshotListener
                }
                allOrders = snapshot?.documents?.mapNotNull { it.data } ?: emptyList()
                recalculateData()
            }
    }

    private fun rebuildDirectory() {
        masterStoreDirectory.clear()
        
        // Step 1: Map from store_requests (High Accuracy for Names & Logos)
        allStoreRequests.forEach { data ->
            val uid = data["userId"]?.toString() ?: data["vendorId"]?.toString() ?: ""
            val name = data["storeName"]?.toString() ?: ""
            val logo = data["logoUrl"]?.toString() ?: data["imageUrl"]?.toString() ?: ""
            if (uid.isNotEmpty() && name.isNotEmpty()) {
                masterStoreDirectory[uid] = Pair(name, logo.ifEmpty { null })
            }
        }
        
        // Step 2: Map from users (Fallback for missing entries or logos)
        allVendors.forEach { data ->
            val uid = data["uid"]?.toString() ?: ""
            if (uid.isNotEmpty()) {
                val existing = masterStoreDirectory[uid]
                val name = existing?.first ?: data["storeName"]?.toString() ?: data["name"]?.toString() ?: ""
                val pic = existing?.second ?: data["profileImageUrl"]?.toString() ?: data["logoUrl"]?.toString() ?: ""
                
                if (name.isNotEmpty()) {
                    masterStoreDirectory[uid] = Pair(name, pic.ifEmpty { null })
                }
            }
        }
    }

    fun setTimeFilter(filter: String) {
        _state.update { it.copy(selectedFilter = filter, specificDate = null) }
        recalculateData()
    }

    fun setSpecificDate(dateMillis: Long) {
        _state.update { it.copy(specificDate = dateMillis, selectedFilter = "Custom Date") }
        recalculateData()
    }

    private fun recalculateData() {
        rebuildDirectory() // Ensure naming directory is fresh
        
        val now = System.currentTimeMillis()
        val cutoffTime = when (_state.value.selectedFilter) {
            "Last 7 Days" -> now - (7L * 24 * 60 * 60 * 1000)
            "Last 14 Days" -> now - (14L * 24 * 60 * 60 * 1000)
            "Last 1 Month" -> now - (30L * 24 * 60 * 60 * 1000)
            "Last 1 Year" -> now - (365L * 24 * 60 * 60 * 1000)
            else -> 0L
        }

        // 1. KYC Revenue
        var totalKycRevenue = 0.0
        val countedVendors = mutableSetOf<String>()

        allVendors.forEach { data ->
            val uid = data["uid"]?.toString() ?: ""
            val role = data["role"]?.toString() ?: ""
            if ((role == "vendor" || data.containsKey("storeName")) && uid.isNotEmpty()) {
                val status = (data["storeStatus"] ?: data["status"])?.toString() ?: ""
                if (status.lowercase() != "rejected") {
                    totalKycRevenue += safeToDouble(data["registrationFeePaid"])
                    countedVendors.add(uid)
                }
            }
        }
        
        allStoreRequests.forEach { data ->
            val vId = data["userId"]?.toString() ?: data["vendorId"]?.toString() ?: ""
            if (vId.isNotEmpty() && !countedVendors.contains(vId)) {
                val status = data["status"]?.toString() ?: ""
                if (status.lowercase() != "rejected") {
                    totalKycRevenue += safeToDouble(data["registrationFeePaid"])
                    countedVendors.add(vId)
                }
            }
        }

        // 2. Orders & Commission
        var totalGrossRev = 0.0
        var totalCommission = 0.0
        val vendorRevenues = mutableMapOf<String, Double>()
        val dailyMap = mutableMapOf<Long, Float>()

        allOrders.forEach { order ->
            val orderTime = extractTimestamp(order)
            val matchesDate = _state.value.specificDate?.let { isSameDay(orderTime, it) } ?: (orderTime >= cutoffTime)
            val status = order["status"]?.toString() ?: "processing"
            
            if (matchesDate && status.equals("Delivered", ignoreCase = true)) {
                // Aggressive Vendor ID identification
                val vId = order["vendorId"]?.toString() 
                    ?: order["storeId"]?.toString() 
                    ?: order["vendorID"]?.toString() 
                    ?: "Unknown"

                // Robust price mapping
                var itemsValue = 0.0
                val items = order["items"] as? List<Map<String, Any>>
                if (!items.isNullOrEmpty()) {
                    items.forEach { itm ->
                        val p = safeToDouble(itm["price"]).let { if (it == 0.0) safeToDouble(itm["amount"]) else it }
                        val q = safeToLong(itm["quantity"]).coerceAtLeast(1L)
                        itemsValue += (p * q)
                    }
                } else {
                    val p = safeToDouble(order["price"]).let { if (it == 0.0) safeToDouble(order["amount"]) else it }
                    val q = safeToLong(order["quantity"]).coerceAtLeast(1L)
                    itemsValue = p * q
                }

                val orderTotal = safeToDouble(order["totalAmount"]).let { if (it == 0.0) itemsValue else it }
                totalGrossRev += orderTotal
                totalCommission += (itemsValue * 0.03)
                
                vendorRevenues[vId] = (vendorRevenues[vId] ?: 0.0) + orderTotal
                
                val dayStart = Calendar.getInstance().apply {
                    timeInMillis = orderTime
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                dailyMap[dayStart] = (dailyMap[dayStart] ?: 0f) + orderTotal.toFloat()
            }
        }

        // Generate Chart Data
        val chartData = mutableListOf<Float>()
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        
        val intervalCount = when (_state.value.selectedFilter) {
            "Last 7 Days" -> 7
            "Last 14 Days" -> 14
            "Last 1 Month" -> 30
            "Last 1 Year" -> 12
            else -> 7
        }

        if (_state.value.selectedFilter == "Last 1 Year") {
            for (i in 0 until 12) {
                val monthStart = Calendar.getInstance().apply { add(Calendar.MONTH, -i); set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0) }.timeInMillis
                val monthTotal = dailyMap.filter { it.key >= monthStart && it.key < monthStart + (31L * 24 * 60 * 60 * 1000) }.values.sum()
                chartData.add(monthTotal)
            }
        } else {
            for (i in 0 until intervalCount) {
                chartData.add(dailyMap[cal.timeInMillis] ?: 0f)
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }
        }

        val finalChartData = chartData.reversed()
        val maxVal = finalChartData.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val normalizedGraph = finalChartData.map { it / maxVal }

        // Final Leaderboard Mapping
        val topStores = vendorRevenues.entries
            .sortedByDescending { it.value }
            .mapIndexed { index, entry ->
                val vId = entry.key
                val info = masterStoreDirectory[vId]
                StorePerformanceData(
                    id = vId,
                    name = info?.first ?: "Store ${vId.take(5)}",
                    progress = (entry.value / (if (totalGrossRev > 0) totalGrossRev else 1.0)).toFloat(),
                    revenueValue = entry.value,
                    formattedValue = formatLargeAmount(entry.value),
                    rank = (index + 1).toString(),
                    imageUrl = info?.second
                )
            }.take(20)

        val totalProfit = totalCommission + totalKycRevenue

        _state.update {
            it.copy(
                grossRevenue = totalGrossRev,
                platformCommission = totalCommission,
                kycRevenue = totalKycRevenue,
                netAdminProfit = totalProfit,
                topStores = topStores,
                activityData = normalizedGraph,
                isLoading = false
            )
        }
        generateInsight(totalProfit, totalGrossRev, topStores.firstOrNull()?.name)
    }

    private fun safeToDouble(value: Any?): Double {
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
    }

    private fun safeToLong(value: Any?): Long {
        return when (value) {
            is Number -> value.toLong()
            is String -> value.toLongOrNull() ?: 0L
            else -> 0L
        }
    }

    private fun isSameDay(t1: Long, t2: Long): Boolean {
        val cal1 = Calendar.getInstance().apply { timeInMillis = t1 }
        val cal2 = Calendar.getInstance().apply { timeInMillis = t2 }
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
               cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
    }

    private fun formatLargeAmount(amount: Double): String {
        return when {
            amount >= 1_000_000 -> String.format(Locale.US, "%.1fM", amount / 1_000_000)
            amount >= 100_000 -> String.format(Locale.US, "%.1fL", amount / 100_000)
            amount >= 1_000 -> String.format(Locale.US, "%.1fK", amount / 1_000)
            else -> String.format(Locale.US, "%.0f", amount)
        }
    }

    private fun extractTimestamp(order: Map<String, Any>): Long {
        return when (val t = order["timestamp"]) {
            is com.google.firebase.Timestamp -> t.toDate().time
            is Number -> t.toLong()
            else -> 0L
        }
    }

    private fun generateInsight(profit: Double, gross: Double, topEarner: String?) {
        if (profit == 0.0) return
        viewModelScope.launch {
            try {
                val prompt = "Admin Profit: PKR $profit, Gross: PKR $gross, Top Store: $topEarner. 1-sentence summary."
                val request = GroqChatRequest(
                    model = textModelName,
                    messages = listOf(
                        GroqMessage(role = "system", content = "Financial auditor AI."),
                        GroqMessage(role = "user", content = prompt)
                    )
                )
                val response = groqApiService.getChatCompletion(groqAuthHeader, request)
                if (response.isSuccessful) {
                    response.body()?.choices?.firstOrNull()?.message?.content?.let { insight ->
                        _state.update { it.copy(aiInsight = insight) }
                    }
                }
            } catch (e: Exception) {}
        }
    }

    override fun onCleared() {
        super.onCleared()
        storesListener?.remove()
        requestsListener?.remove()
        ordersListener?.remove()
        profileListener?.remove()
    }
}
