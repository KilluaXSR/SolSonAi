package com.solson.inference.api

import com.solson.core.model.InferenceSettings
import com.solson.core.model.ModelId
import kotlinx.coroutines.flow.StateFlow

enum class InferenceEngineStatus {
    UNLOADED,
    LOADING,
    READY,
    GENERATING,
    ERROR
}

enum class GenerationPhase {
    PREPARING_PROMPT,
    PREFILLING,
    GENERATING,
    FINALIZING
}

data class InferenceEngineState(
    val status: InferenceEngineStatus = InferenceEngineStatus.UNLOADED,
    val activeModelId: ModelId? = null,
    val activeModelPath: String? = null,
    val supportsThinkingToggle: Boolean = false,
    val actualContextSize: Int = 0,
    val lastError: String? = null
)

data class ChatPromptTurn(
    val role: String,
    val content: String
)

data class ModelValidationResult(
    val valid: Boolean,
    val architecture: String = "",
    val hasChatTemplate: Boolean = false,
    val supportsThinkingToggle: Boolean = false,
    val vocabSize: Int = 0,
    val trainedContextSize: Int = 0,
    val error: String? = null
)

data class ModelLoadRequest(
    val modelId: ModelId,
    val modelPath: String,
    val settings: InferenceSettings
)

data class ModelLoadResult(
    val success: Boolean,
    val supportsThinkingToggle: Boolean = false,
    val actualContextSize: Int = 0,
    val loadDurationMs: Long = 0L,
    val error: String? = null
)

data class GenerationRequest(
    val turns: List<ChatPromptTurn>,
    val settings: InferenceSettings
)

data class GenerationResult(
    val success: Boolean,
    val visibleText: String,
    val thinkingText: String? = null,
    val wasCancelled: Boolean = false,
    val promptTokens: Int = 0,
    val generatedTokens: Int = 0,
    val prefillMs: Long = 0L,
    val decodeMs: Long = 0L,
    val tokensPerSecond: Float = 0f,
    val error: String? = null
)

data class BenchmarkRequest(
    val modelPath: String,
    val nThreads: Int,
    val nContext: Int,
    val nBatch: Int,
    val promptTokens: Int = 128,
    val generateTokens: Int = 64
)

data class BenchmarkResult(
    val success: Boolean,
    val promptTokensPerSec: Float = 0f,
    val generateTokensPerSec: Float = 0f,
    val loadMs: Long = 0L,
    val backendDescription: String = "",
    val modelDescription: String = "",
    val error: String? = null
)

interface LocalInferenceEngine {
    val engineState: StateFlow<InferenceEngineState>

    suspend fun validateModelFile(modelPath: String): ModelValidationResult

    suspend fun loadModel(request: ModelLoadRequest): ModelLoadResult

    suspend fun unloadModel()

    suspend fun generateResponse(
        request: GenerationRequest,
        onProgress: (phase: GenerationPhase, generatedTokens: Int) -> Unit = { _, _ -> }
    ): GenerationResult

    fun cancelGeneration()

    suspend fun runBenchmark(request: BenchmarkRequest): BenchmarkResult

    fun getSystemInfo(): String

    fun shutdown()
}
