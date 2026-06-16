package com.superbazaar.admin.data.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.util.UUID

@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId
    val firestoreId: String = UUID.randomUUID().toString(),
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val isUser: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
