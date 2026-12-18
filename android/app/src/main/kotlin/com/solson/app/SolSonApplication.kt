package com.solson.app

import android.app.Application
import android.content.ComponentCallbacks2
import com.solson.core.database.ChatRepository
import com.solson.core.database.MemoryRepository
import com.solson.core.database.ModelRecordRepository
import com.solson.core.database.SolSonDatabase
import com.solson.core.settings.SettingsRepository
import com.solson.feature.modelmanager.ModelDownloadDependenciesProvider
import com.solson.feature.modelmanager.ModelStorageManager
import com.solson.feature.websearch.WebSearchClient
import com.solson.inference.api.LocalInferenceEngine
import com.solson.inference.nativeengine.NativeLlamaEngine

class SolSonApplication : Application(), ModelDownloadDependenciesProvider {
    val database: SolSonDatabase by lazy { SolSonDatabase.getInstance(this) }
    val chatRepository: ChatRepository by lazy {
        ChatRepository(database.conversationDao(), database.messageDao())
    }
    val memoryRepository: MemoryRepository by lazy {
        MemoryRepository(database.memoryDao())
    }
    val modelRecordRepository: ModelRecordRepository by lazy {
        ModelRecordRepository(database.modelRecordDao())
    }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val webSearchClient: WebSearchClient by lazy { WebSearchClient() }

    private val nativeEngine: NativeLlamaEngine by lazy { NativeLlamaEngine(this) }
    override val inferenceEngine: LocalInferenceEngine
        get() = nativeEngine

    val modelStorageManager: ModelStorageManager by lazy {
        ModelStorageManager(
            context = this,
            modelRecordRepository = modelRecordRepository,
            inferenceEngine = inferenceEngine
        )
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
        ) {
            nativeEngine.onMemoryPressureTrim()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        nativeEngine.onMemoryPressureTrim()
    }
}
