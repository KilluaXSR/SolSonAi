package com.solson.core.model

enum class AppThemeMode(val wireValue: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromWire(value: String?): AppThemeMode =
            entries.firstOrNull { it.wireValue == value } ?: SYSTEM
    }
}

enum class AppLanguage(val tag: String) {
    EN("en"),
    AR("ar");

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: EN
    }
}

enum class MessageRole(val wireValue: String) {
    USER("user"),
    ASSISTANT("assistant"),
    SYSTEM("system");

    companion object {
        fun fromWire(value: String?): MessageRole =
            entries.firstOrNull { it.wireValue == value } ?: USER
    }
}

enum class MessageFeedback(val wireValue: Int) {
    NONE(0),
    LIKE(1),
    DISLIKE(-1);

    companion object {
        fun fromWire(value: Int): MessageFeedback =
            entries.firstOrNull { it.wireValue == value } ?: NONE
    }
}

data class ChatMessage(
    val id: String,
    val conversationId: String,
    val role: MessageRole,
    val content: String,
    val reasoningContent: String? = null,
    val createdAtMillis: Long,
    val modelShortCode: String? = null,
    val tokensPerSecond: Float? = null,
    val latencyMs: Long? = null,
    val feedback: MessageFeedback = MessageFeedback.NONE,
    val isError: Boolean = false
)

data class Conversation(
    val id: String,
    val title: String,
    val sequenceNumber: Int,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val activeModelWireId: String? = null
)

data class UserMemoryProfile(
    val name: String = "",
    val userDescription: String = "",
    val interestingTopic: String = "",
    val generalCharacteristic: String = "",
    val updatedAtMillis: Long = 0L
) {
    fun isEmpty(): Boolean =
        name.isBlank() &&
            userDescription.isBlank() &&
            interestingTopic.isBlank() &&
            generalCharacteristic.isBlank()
}

data class MemoryNote(
    val id: String,
    val title: String,
    val content: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

data class InferenceSettings(
    val activeModelId: ModelId = ModelId.N1,
    val nThreads: Int = 4,
    val nContext: Int = 1024,
    val nBatch: Int = 256,
    val maxTokens: Int = 512,
    val temperature: Float = 0.6f,
    val topP: Float = 0.95f,
    val topK: Int = 40,
    val repeatPenalty: Float = 1.1f,
    val enableThinking: Boolean = false,
    val includeMemoryInPrompt: Boolean = true
)

data class WebSearchResult(
    val title: String,
    val url: String,
    val snippet: String,
    val source: String
)

enum class WebSearchProviderKind {
    BRAVE_API,
    WIKIPEDIA_API
}

data class WebSearchResponse(
    val query: String,
    val provider: WebSearchProviderKind,
    val results: List<WebSearchResult>,
    val errorMessage: String? = null
)
