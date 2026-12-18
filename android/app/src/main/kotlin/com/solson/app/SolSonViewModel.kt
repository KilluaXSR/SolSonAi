package com.solson.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.solson.core.model.AppLanguage
import com.solson.core.model.AppThemeMode
import com.solson.core.model.ChatMessage
import com.solson.core.model.Conversation
import com.solson.core.model.InferenceSettings
import com.solson.core.model.MemoryNote
import com.solson.core.model.MessageFeedback
import com.solson.core.model.ModelId
import com.solson.core.model.ModelState
import com.solson.core.model.UserMemoryProfile
import com.solson.core.settings.AppSettings
import com.solson.feature.chat.ChatCoordinator
import com.solson.feature.chat.ChatUiSessionState
import com.solson.inference.api.BenchmarkRequest
import com.solson.inference.api.BenchmarkResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SolSonViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SolSonApplication

    val settings: StateFlow<AppSettings> = app.settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    val models: StateFlow<List<ModelState>> = app.modelStorageManager.observeModels().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val conversations: StateFlow<List<Conversation>> = app.chatRepository.observeConversations().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val memoryProfile: StateFlow<UserMemoryProfile> = app.memoryRepository.observeProfile().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserMemoryProfile()
    )

    val memoryNotes: StateFlow<List<MemoryNote>> = app.memoryRepository.observeNotes().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val chatCoordinator = ChatCoordinator(
        context = app,
        scope = viewModelScope,
        chatRepository = app.chatRepository,
        memoryRepository = app.memoryRepository,
        modelRecordRepository = app.modelRecordRepository,
        inferenceEngine = app.inferenceEngine,
        webSearchClient = app.webSearchClient
    )

    val chatSession: StateFlow<ChatUiSessionState> = chatCoordinator.session

    val activeMessages: StateFlow<List<ChatMessage>> = chatCoordinator.session
        .flatMapLatest { session ->
            val id = session.activeConversationId
            if (id == null) flowOf(emptyList()) else app.chatRepository.observeMessages(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _benchmarkRunning = MutableStateFlow(false)
    val benchmarkRunning: StateFlow<Boolean> = _benchmarkRunning.asStateFlow()

    private val _benchmarkResult = MutableStateFlow<BenchmarkResult?>(null)
    val benchmarkResult: StateFlow<BenchmarkResult?> = _benchmarkResult.asStateFlow()

    init {
        viewModelScope.launch {
            app.modelStorageManager.reconcileDiskState()
        }
    }

    fun availableStorageBytes(): Long = app.modelStorageManager.getAvailableStorageBytes()
    fun estimatedFreeRamMb(): Long = app.modelStorageManager.getEstimatedFreeRamMb()

    fun reconcileModels() {
        viewModelScope.launch { app.modelStorageManager.reconcileDiskState() }
    }

    fun downloadModel(modelId: ModelId) {
        viewModelScope.launch { app.modelStorageManager.startOrResumeDownload(modelId) }
    }

    fun pauseDownload(modelId: ModelId) {
        viewModelScope.launch { app.modelStorageManager.pauseDownload(modelId) }
    }

    fun cancelDownload(modelId: ModelId) {
        viewModelScope.launch { app.modelStorageManager.cancelDownload(modelId) }
    }

    fun deleteModel(modelId: ModelId) {
        viewModelScope.launch { app.modelStorageManager.deleteModel(modelId) }
    }

    fun selectActiveModel(modelId: ModelId) {
        viewModelScope.launch {
            if (app.inferenceEngine.engineState.value.activeModelId != null &&
                app.inferenceEngine.engineState.value.activeModelId != modelId
            ) {
                app.inferenceEngine.unloadModel()
            }
            app.settingsRepository.setActiveModel(modelId)
        }
    }

    fun importLocalGguf(modelId: ModelId, uri: Uri) {
        viewModelScope.launch { app.modelStorageManager.importLocalGguf(modelId, uri) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { app.settingsRepository.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { app.settingsRepository.setLanguage(language) }
    }

    fun updateInference(transform: (InferenceSettings) -> InferenceSettings) {
        viewModelScope.launch { app.settingsRepository.updateInferenceSettings(transform) }
    }

    fun applyRmx3834Preset() {
        viewModelScope.launch { app.settingsRepository.applyRmx3834SafePreset() }
    }

    fun setWebSearchEnabled(enabled: Boolean) {
        viewModelScope.launch { app.settingsRepository.setWebSearchEnabled(enabled) }
    }

    fun saveBraveKey(key: String) {
        viewModelScope.launch { app.settingsRepository.setBraveSearchApiKey(key) }
    }

    fun runBenchmark() {
        if (_benchmarkRunning.value) return
        viewModelScope.launch {
            _benchmarkRunning.value = true
            try {
                val curSettings = settings.value
                val active = models.value.firstOrNull { it.spec.id == curSettings.inference.activeModelId }
                val path = active?.localFilePath
                if (path.isNullOrBlank()) {
                    _benchmarkResult.value = BenchmarkResult(
                        success = false,
                        error = "Active model is not downloaded or verified"
                    )
                } else {
                    _benchmarkResult.value = app.inferenceEngine.runBenchmark(
                        BenchmarkRequest(
                            modelPath = path,
                            nThreads = curSettings.inference.nThreads,
                            nContext = curSettings.inference.nContext,
                            nBatch = curSettings.inference.nBatch
                        )
                    )
                }
            } finally {
                _benchmarkRunning.value = false
            }
        }
    }

    fun saveMemoryProfile(profile: UserMemoryProfile) {
        viewModelScope.launch { app.memoryRepository.saveProfile(profile) }
    }

    fun upsertMemoryNote(id: String?, title: String, content: String) {
        viewModelScope.launch { app.memoryRepository.upsertNote(id, title, content) }
    }

    fun deleteMemoryNote(id: String) {
        viewModelScope.launch { app.memoryRepository.deleteNote(id) }
    }

    fun clearAllMemory() {
        viewModelScope.launch { app.memoryRepository.clearAllMemory() }
    }

    fun sendChatPrompt(prompt: String, useWebSearch: Boolean) {
        chatCoordinator.sendUserMessage(prompt, useWebSearch, settings.value)
    }

    fun regenerateMessage(msg: ChatMessage, useWebSearch: Boolean) {
        chatCoordinator.regenerateAssistantMessage(msg, useWebSearch, settings.value)
    }

    fun stopGeneration() = chatCoordinator.stopGeneration()
    fun setFeedback(messageId: String, feedback: MessageFeedback) = chatCoordinator.setFeedback(messageId, feedback)
}
