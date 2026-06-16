package com.superbazaar.admin.data.remote.groq

data class GroqChatRequest(
    val model: String,
    val messages: List<GroqMessage>,
    val temperature: Double? = null,
    val max_tokens: Int? = null,
    val top_p: Double? = null,
    val stream: Boolean? = false,
    val stop: List<String>? = null
)

data class GroqMessage(
    val role: String,
    val content: Any // Can be String or List<GroqContentPart>
)

data class GroqContentPart(
    val type: String,
    val text: String? = null,
    val image_url: GroqImageUrl? = null
)

data class GroqImageUrl(
    val url: String // data:image/jpeg;base64,{base64_image}
)

data class GroqChatResponse(
    val id: String,
    val choices: List<GroqChoice>,
    val created: Long,
    val model: String,
    val usage: GroqUsage? = null
)

data class GroqChoice(
    val index: Int,
    val message: GroqResponseMessage,
    val finish_reason: String? = null
)

data class GroqResponseMessage(
    val role: String,
    val content: String
)

data class GroqUsage(
    val prompt_tokens: Int,
    val completion_tokens: Int,
    val total_tokens: Int
)
