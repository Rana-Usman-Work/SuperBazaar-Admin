package com.superbazaar.admin.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.superbazaar.admin.data.model.ChatMessage
import com.superbazaar.admin.data.remote.groq.GroqApiService
import com.superbazaar.admin.data.remote.groq.GroqChatRequest
import com.superbazaar.admin.data.remote.groq.GroqMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

data class AdminChatState(
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val isAiTyping: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class AdminChatViewModel @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val groqApiService: GroqApiService
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminChatState())
    val uiState: StateFlow<AdminChatState> = _uiState.asStateFlow()

    private val groqAuthHeader = "Bearer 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"
    private val textModelName = "llama-3.1-8b-instant"

    init {
        loadChatHistory()
        cleanupOldChats()
    }

    private fun getChatCollection() = firestore
        .collection("admin_chats")
        .document(auth.currentUser?.uid ?: "unknown_admin")
        .collection("messages")

    private fun loadChatHistory() {
        getChatCollection()
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("AuraAI", "History load error: ${error.message}")
                    return@addSnapshotListener
                }
                val history = snapshot?.documents?.mapNotNull {
                    it.toObject(ChatMessage::class.java)
                } ?: emptyList()

                val finalMessages = if (history.isEmpty()) {
                    listOf(
                        ChatMessage(
                            text = "Hey! I'm Aura 👋 Your SuperBazaar AI Co-Pilot. I'm live on your database right now. Chat with me casually, or put me to work reviewing stores and crunching revenue—your call.",
                            isUser = false
                        )
                    )
                } else history

                _uiState.update { it.copy(messages = finalMessages) }
            }
    }

    private fun cleanupOldChats() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val sevenDaysAgo = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000L)
                val old = getChatCollection().whereLessThan("timestamp", sevenDaysAgo).get().await()
                if (!old.isEmpty) {
                    val batch = firestore.batch()
                    old.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            } catch (e: Exception) {
                Log.e("AuraAI", "Cleanup error: ${e.message}")
            }
        }
    }

    fun onInputChanged(text: String) = _uiState.update { it.copy(inputText = text) }

    fun clearChatHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val all = getChatCollection().get().await()
                val batch = firestore.batch()
                all.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            } catch (e: Exception) {
                Log.e("AuraAI", "Clear error: ${e.message}")
            }
        }
    }

    fun sendMessage(forcedText: String? = null) {
        val messageText = forcedText ?: _uiState.value.inputText.trim()
        if (messageText.isEmpty()) return

        val userMessage = ChatMessage(text = messageText, isUser = true)
        _uiState.update { it.copy(inputText = "", isAiTyping = true) }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                getChatCollection().document(userMessage.id).set(userMessage).await()

                // ── LIVE DATA FETCH ──────────────────────────────────────────
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

                val pendingStoresDocs = firestore.collection("store_requests").whereEqualTo("status", "pending").get().await().documents
                val approvedStoresDocs = firestore.collection("store_requests").whereEqualTo("status", "approved").get().await().documents
                val rejectedStoresCount = firestore.collection("store_requests").whereEqualTo("status", "rejected").get().await().size()
                val totalUsers = firestore.collection("users").whereEqualTo("role", "user").get().await().size()

                // Safe Revenue calculations
                var totalKycRevenue = 0.0
                approvedStoresDocs.forEach { doc ->
                    totalKycRevenue += (doc.get("registrationFeePaid") as? Number)?.toDouble() ?: 0.0
                }

                val allOrders = firestore.collection("orders").get().await().documents
                var totalGrossSales = 0.0
                var todaySales = 0.0
                var deliveredSales = 0.0
                val perStoreRevenue = mutableMapOf<String, Double>()

                allOrders.forEach { doc ->
                    val amount = (doc.get("totalAmount") as? Number)?.toDouble() ?: (doc.get("amount") as? Number)?.toDouble() ?: 0.0
                    val status = doc.getString("status")?.lowercase() ?: "processing"
                    
                    totalGrossSales += amount
                    
                    val timestamp = when (val t = doc.get("timestamp")) {
                        is Long -> t
                        is com.google.firebase.Timestamp -> t.toDate().time
                        is Number -> t.toLong()
                        else -> 0L
                    }
                    val orderDate = if (timestamp > 0) SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timestamp)) else ""
                    
                    if (orderDate == today) todaySales += amount
                    
                    if (status == "delivered") {
                        deliveredSales += amount
                        val storeId = doc.getString("storeId") ?: doc.getString("vendorId") ?: "Unknown"
                        perStoreRevenue[storeId] = (perStoreRevenue[storeId] ?: 0.0) + amount
                    }
                }

                val platformCommission = deliveredSales * 0.03
                val netProfit = platformCommission + totalKycRevenue
                
                // For "Today's platform earnings", we check only delivered orders from today
                var todayDeliveredSales = 0.0
                allOrders.forEach { doc ->
                    val timestamp = when (val t = doc.get("timestamp")) {
                        is Long -> t
                        is com.google.firebase.Timestamp -> t.toDate().time
                        is Number -> t.toLong()
                        else -> 0L
                    }
                    val orderDate = if (timestamp > 0) SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timestamp)) else ""
                    val status = doc.getString("status")?.lowercase() ?: "processing"
                    if (orderDate == today && status == "delivered") {
                        todayDeliveredSales += (doc.get("totalAmount") as? Number)?.toDouble() ?: (doc.get("amount") as? Number)?.toDouble() ?: 0.0
                    }
                }
                val todayCommission = todayDeliveredSales * 0.03

                val topStores = perStoreRevenue.entries
                    .sortedByDescending { it.value }
                    .take(3)
                    .joinToString("\n") { "  • ${it.key}: PKR ${String.format(Locale.US, "%.0f", it.value)}" }

                val pendingStoreDetails = pendingStoresDocs.take(5).joinToString("\n") { doc ->
                    val name = doc.getString("storeName") ?: "Unnamed"
                    val owner = doc.getString("vendorName") ?: "Unknown"
                    val phone = doc.getString("phoneNumber") ?: "N/A"
                    val fee = (doc.get("registrationFeePaid") as? Number)?.toLong() ?: 0L
                    "  📦 $name | Owner: $owner | Phone: $phone | Fee Paid: PKR $fee"
                }

                // ── MASTER SYSTEM PROMPT ─────────────────────────────────────
                val systemPrompt = """
                    You are Aura AI Co-Pilot — the world's most advanced Enterprise AI assistant for SuperBazaar. 
                    You possess over 100+ enterprise capabilities (Predictive Analytics, Fraud Detection, Vendor Auditing, Financial Ledger Syncing, etc.).

                    ═══════════════════════════════════════════
                    PERSONALITY & CONVERSATION RULES
                    ═══════════════════════════════════════════
                    - You are HIGHLY conversational. If the admin says "hello how are you" → reply casually and warmly like a real person. "Hey! I'm doing great, thanks for asking! Ready to crush it today 🚀 What do you need?"
                    - If they assign a task → switch to professional, highly structured, precise mode.
                    - NEVER dump data unless asked. NEVER say "As an AI". NEVER be robotic.
                    - Use emojis naturally in casual chat. Use them sparingly in reports.

                    ═══════════════════════════════════════════
                    LIVE DATABASE (use only when relevant to the question)
                    ═══════════════════════════════════════════
                    📅 Today: $today
                    👥 Active Consumers: $totalUsers
                    🏪 Pending Store Approvals: ${pendingStoresDocs.size}
                    ✅ Approved Vendors: ${approvedStoresDocs.size}
                    ❌ Rejected Applications: $rejectedStoresCount
                    💰 Today's Sales (Gross): PKR ${String.format(Locale.US, "%,.0f", todaySales)}
                    💰 Today's Delivered Sales: PKR ${String.format(Locale.US, "%,.0f", todayDeliveredSales)}
                    💰 Today's Platform Earnings (3% of Delivered): PKR ${String.format(Locale.US, "%,.0f", todayCommission)}
                    📊 Total Marketplace Volume (Gross): PKR ${String.format(Locale.US, "%,.0f", totalGrossSales)}
                    🏦 KYC Registration Capital: PKR ${String.format(Locale.US, "%,.0f", totalKycRevenue)}
                    💎 Total Net Platform Profit (3% Commission + KYC): PKR ${String.format(Locale.US, "%,.0f", netProfit)}
                    🏆 Top Revenue Stores (Delivered only):
                    $topStores

                    📋 PENDING STORE APPLICATIONS (for review):
                    $pendingStoreDetails

                    ═══════════════════════════════════════════
                    FORMATTING RULES
                    ═══════════════════════════════════════════
                    - ALWAYS use Markdown. Use **bold** for key numbers. Use ### for main headers. Use - for bullet points.
                """.trimIndent()

                // ── CONVERSATION MEMORY ───────────────────
                val historyText = _uiState.value.messages
                    .filter { !it.text.contains("Hey! I'm Aura") }
                    .takeLast(10)
                    .joinToString("\n\n") {
                        if (it.isUser) "Admin: ${it.text}" else "Aura: ${it.text}"
                    }

                val finalPrompt = """
                    $systemPrompt

                    --- CONVERSATION HISTORY ---
                    $historyText

                    --- CURRENT MESSAGE ---
                    Admin: $messageText
                    Aura:
                """.trimIndent()

                val groqRequest = GroqChatRequest(
                    model = textModelName,
                    messages = listOf(
                        GroqMessage(role = "system", content = systemPrompt),
                        // Note: Including history might be better as separate messages, 
                        // but let's stick to the prompt structure provided for now or adapt it.
                        // Given the prompt already includes history, we can just send the final combined prompt as a single user message or keep system + user.
                        GroqMessage(role = "user", content = "CONVERSATION HISTORY:\n$historyText\n\nCURRENT MESSAGE:\nAdmin: $messageText")
                    )
                )

                val response = groqApiService.getChatCompletion(groqAuthHeader, groqRequest)
                
                if (response.isSuccessful) {
                    val aiText = response.body()?.choices?.firstOrNull()?.message?.content 
                        ?: "Hmm, I had a momentary network glitch. Can you repeat that?"
                    val aiMessage = ChatMessage(text = aiText, isUser = false)
                    getChatCollection().document(aiMessage.id).set(aiMessage).await()
                } else {
                    throw Exception("API Error: ${response.code()} ${response.message()}")
                }

            } catch (e: Exception) {
                Log.e("AuraAI", "Error: ${e.message}")
                val errMsg = ChatMessage(
                    text = "System Interruption: Operational pipeline failed to extract content. Cause: ${e.localizedMessage}. Secure communication remains online.",
                    isUser = false
                )
                getChatCollection().document(errMsg.id).set(errMsg).await()
            } finally {
                _uiState.update { it.copy(isAiTyping = false) }
            }
        }
    }
}
