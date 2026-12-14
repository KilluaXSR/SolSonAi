package com.solson.inference.nativeengine

import android.app.ActivityManager
import android.content.Context
import com.solson.core.model.OutputSanitizer
import com.solson.inference.api.BenchmarkRequest
import com.solson.inference.api.BenchmarkResult
import com.solson.inference.api.GenerationPhase
import com.solson.inference.api.GenerationRequest
import com.solson.inference.api.GenerationResult
import com.solson.inference.api.InferenceEngineState
import com.solson.inference.api.InferenceEngineStatus
import com.solson.inference.api.LocalInferenceEngine
import com.solson.inference.api.ModelLoadRequest
import com.solson.inference.api.ModelLoadResult
import com.solson.inference.api.ModelValidationResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class NativeLlamaEngine(
    private val context: Context,
    private val inferenceDispatcher: CoroutineDispatcher = Dispatchers.Default
) : LocalInferenceEngine {

    private val json = Json { ignoreUnknownKeys = true }
    private val opMutex = Mutex()

    private val _engineState = MutableStateFlow(InferenceEngineState())
    override val engineState: StateFlow<InferenceEngineState> = _engineState.asStateFlow()

    @Volatile
    private var initialized = false

    private fun ensureInit() {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    val nativeDir = context.applicationInfo.nativeLibraryDir.orEmpty()
                    NativeLlamaBridge.nativeInit(nativeDir)
                    initialized = true
                }
            }
        }
    }

    override suspend fun validateModelFile(modelPath: String): ModelValidationResult =
        withContext(Dispatchers.IO) {
            opMutex.withLock {
                ensureInit()
                val raw = NativeLlamaBridge.nativeValidateGguf(modelPath)
                val parsed = runCatching { json.decodeFromString<JniValidationResponse>(raw) }.getOrNull()
                if (parsed == null) {
                    ModelValidationResult(valid = false, error = "Invalid GGUF probe response")
                } else {
                    ModelValidationResult(
                        valid = parsed.valid,
                        architecture = parsed.arch,
                        hasChatTemplate = parsed.hasChatTemplate,
                        supportsThinkingToggle = parsed.supportsEnableThinking,
                        vocabSize = parsed.vocabSize,
                        trainedContextSize = parsed.nCtxTrain,
                        error = parsed.error.ifBlank { null }
                    )
                }
            }
        }

    override suspend fun loadModel(request: ModelLoadRequest): ModelLoadResult =
        withContext(inferenceDispatcher) {
            opMutex.withLock {
                ensureInit()
                val file = File(request.modelPath)
                if (!file.exists() || !file.canRead()) {
                    val err = "Model file not found at ${request.modelPath}"
                    _engineState.value = InferenceEngineState(
                        status = InferenceEngineStatus.ERROR,
                        lastError = err
                    )
                    return@withLock ModelLoadResult(success = false, error = err)
                }

                // ActivityManager.MemoryInfo is only a soft initial heuristic, never a hard guarantee.
                // Actual native allocation failure is still handled gracefully if nativeLoad returns error.
                val memEstimate = readMemoryEstimateMb()
                val fileSizeMb = file.length() / (1024L * 1024L)
                if (memEstimate.lowMemory && memEstimate.availMb < (fileSizeMb / 2L)) {
                    NativeLlamaBridge.nativeUnloadModel()
                }

                _engineState.value = InferenceEngineState(
                    status = InferenceEngineStatus.LOADING,
                    activeModelId = request.modelId,
                    activeModelPath = request.modelPath
                )

                val raw = NativeLlamaBridge.nativeLoadModel(
                    modelPath = request.modelPath,
                    nCtx = request.settings.nContext,
                    nBatch = request.settings.nBatch,
                    nThreads = request.settings.nThreads,
                    nThreadsBatch = request.settings.nThreads
                )
                val parsed = runCatching { json.decodeFromString<JniLoadResponse>(raw) }.getOrNull()
                if (parsed == null || !parsed.ok) {
                    val err = parsed?.error?.ifBlank { null }
                        ?: "Native engine failed to load ${request.modelId.name} (free RAM est: ${memEstimate.availMb} MB)"
                    _engineState.value = InferenceEngineState(
                        status = InferenceEngineStatus.ERROR,
                        lastError = err
                    )
                    ModelLoadResult(success = false, error = err)
                } else {
                    _engineState.value = InferenceEngineState(
                        status = InferenceEngineStatus.READY,
                        activeModelId = request.modelId,
                        activeModelPath = request.modelPath,
                        supportsThinkingToggle = parsed.supportsThinkingToggle,
                        actualContextSize = parsed.nCtxActual
                    )
                    ModelLoadResult(
                        success = true,
                        supportsThinkingToggle = parsed.supportsThinkingToggle,
                        actualContextSize = parsed.nCtxActual,
                        loadDurationMs = parsed.loadMs
                    )
                }
            }
        }

    override suspend fun unloadModel() {
        withContext(inferenceDispatcher) {
            opMutex.withLock {
                if (initialized) {
                    NativeLlamaBridge.nativeUnloadModel()
                }
                _engineState.value = InferenceEngineState(status = InferenceEngineStatus.UNLOADED)
            }
        }
    }

    override suspend fun generateResponse(
        request: GenerationRequest,
        onProgress: (phase: GenerationPhase, generatedTokens: Int) -> Unit
    ): GenerationResult = withContext(inferenceDispatcher) {
        opMutex.withLock {
            ensureInit()
            val prevState = _engineState.value
            if (prevState.status != InferenceEngineStatus.READY && prevState.status != InferenceEngineStatus.GENERATING) {
                return@withLock GenerationResult(
                    success = false,
                    visibleText = "",
                    error = "Model is not loaded"
                )
            }

            _engineState.value = prevState.copy(status = InferenceEngineStatus.GENERATING, lastError = null)

            var latestPhase = GenerationPhase.PREPARING_PROMPT
            val callback = object : NativeLlamaBridge.GenerationCallback {
                override fun onPhase(phaseCode: Int) {
                    latestPhase = when (phaseCode) {
                        0 -> GenerationPhase.PREPARING_PROMPT
                        1 -> GenerationPhase.PREFILLING
                        2 -> GenerationPhase.GENERATING
                        else -> GenerationPhase.FINALIZING
                    }
                    onProgress(latestPhase, 0)
                }

                override fun onTokenCount(count: Int) {
                    onProgress(GenerationPhase.GENERATING, count)
                }
            }

            val wireTurns = request.turns.map { JniChatTurn(it.role, it.content) }
            val messagesJson = json.encodeToString(wireTurns)

            val raw = NativeLlamaBridge.nativeGenerateChatResponse(
                messagesJson = messagesJson,
                enableThinking = request.settings.enableThinking,
                maxTokens = request.settings.maxTokens,
                temperature = request.settings.temperature,
                topP = request.settings.topP,
                topK = request.settings.topK,
                repeatPenalty = request.settings.repeatPenalty,
                callback = callback
            )

            val parsed = runCatching { json.decodeFromString<JniGenerateResponse>(raw) }.getOrNull()
            _engineState.value = prevState.copy(status = InferenceEngineStatus.READY)

            if (parsed == null || !parsed.ok) {
                return@withLock GenerationResult(
                    success = false,
                    visibleText = "",
                    error = parsed?.error?.ifBlank { null } ?: "Native generation failed"
                )
            }

            val sanitized = OutputSanitizer.sanitizeAssistantOutput(
                rawContent = parsed.content,
                nativeReasoning = parsed.reasoning,
                keepThinking = request.settings.enableThinking
            )

            GenerationResult(
                success = true,
                visibleText = sanitized.visibleText,
                thinkingText = sanitized.thinkingText,
                wasCancelled = parsed.cancelled,
                promptTokens = parsed.promptTokens,
                generatedTokens = parsed.generatedTokens,
                prefillMs = parsed.prefillMs,
                decodeMs = parsed.decodeMs,
                tokensPerSecond = parsed.tokPerSec.toFloat()
            )
        }
    }

    override fun cancelGeneration() {
        if (initialized) {
            NativeLlamaBridge.nativeRequestAbort()
        }
    }

    override suspend fun runBenchmark(request: BenchmarkRequest): BenchmarkResult =
        withContext(inferenceDispatcher) {
            opMutex.withLock {
                ensureInit()
                _engineState.value = InferenceEngineState(status = InferenceEngineStatus.UNLOADED)
                val raw = NativeLlamaBridge.nativeRunBenchmark(
                    modelPath = request.modelPath,
                    nThreads = request.nThreads,
                    nCtx = request.nContext,
                    nBatch = request.nBatch,
                    ppTokens = request.promptTokens,
                    tgTokens = request.generateTokens
                )
                val parsed = runCatching { json.decodeFromString<JniBenchmarkResponse>(raw) }.getOrNull()
                if (parsed == null || !parsed.ok) {
                    BenchmarkResult(
                        success = false,
                        error = parsed?.error?.ifBlank { null } ?: "Benchmark execution failed"
                    )
                } else {
                    BenchmarkResult(
                        success = true,
                        promptTokensPerSec = parsed.ppTokPerSec.toFloat(),
                        generateTokensPerSec = parsed.tgTokPerSec.toFloat(),
                        loadMs = parsed.loadMs,
                        backendDescription = parsed.backend,
                        modelDescription = parsed.modelDesc
                    )
                }
            }
        }

    override fun getSystemInfo(): String {
        ensureInit()
        return NativeLlamaBridge.nativeSystemInfo()
    }

    override fun shutdown() {
        if (initialized) {
            NativeLlamaBridge.nativeShutdown()
            initialized = false
            _engineState.value = InferenceEngineState(status = InferenceEngineStatus.UNLOADED)
        }
    }

    fun onMemoryPressureTrim() {
        if (_engineState.value.status == InferenceEngineStatus.READY) {
            NativeLlamaBridge.nativeUnloadModel()
            _engineState.value = InferenceEngineState(status = InferenceEngineStatus.UNLOADED)
        }
    }

    private data class MemoryEstimate(val availMb: Long, val lowMemory: Boolean)

    private fun readMemoryEstimateMb(): MemoryEstimate {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return MemoryEstimate(0L, false)
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return MemoryEstimate(
            availMb = info.availMem / (1024L * 1024L),
            lowMemory = info.lowMemory
        )
    }

    @Serializable
    private data class JniChatTurn(val role: String, val content: String)

    @Serializable
    private data class JniValidationResponse(
        val valid: Boolean = false,
        val arch: String = "",
        val vocabSize: Int = 0,
        val nCtxTrain: Int = 0,
        val hasChatTemplate: Boolean = false,
        val supportsEnableThinking: Boolean = false,
        val error: String = ""
    )

    @Serializable
    private data class JniLoadResponse(
        val ok: Boolean = false,
        val supportsThinkingToggle: Boolean = false,
        val nCtxActual: Int = 0,
        val loadMs: Long = 0L,
        val error: String = ""
    )

    @Serializable
    private data class JniGenerateResponse(
        val ok: Boolean = false,
        val content: String = "",
        val reasoning: String = "",
        val cancelled: Boolean = false,
        val promptTokens: Int = 0,
        val generatedTokens: Int = 0,
        val prefillMs: Long = 0L,
        val decodeMs: Long = 0L,
        val tokPerSec: Double = 0.0,
        val error: String = ""
    )

    @Serializable
    private data class JniBenchmarkResponse(
        val ok: Boolean = false,
        val loadMs: Long = 0L,
        val ppTokPerSec: Double = 0.0,
        val tgTokPerSec: Double = 0.0,
        val backend: String = "",
        val modelDesc: String = "",
        val error: String = ""
    )
}
