package com.solson.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.solson.core.model.AppLanguage
import com.solson.core.model.AppThemeMode
import com.solson.core.model.InferenceSettings
import com.solson.core.model.ModelId
import com.solson.core.model.VerifiedModelCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.solsonSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "solson_settings"
)

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.EN,
    val inference: InferenceSettings = InferenceSettings(),
    val webSearchEnabled: Boolean = false,
    val braveSearchApiKey: String = ""
)

object SettingsPreferencesMapper {
    val KEY_THEME = stringPreferencesKey("theme_mode")
    val KEY_LANGUAGE = stringPreferencesKey("app_language")
    val KEY_ACTIVE_MODEL = stringPreferencesKey("active_model_id")
    val KEY_THREADS = intPreferencesKey("n_threads")
    val KEY_CONTEXT = intPreferencesKey("n_context")
    val KEY_BATCH = intPreferencesKey("n_batch")
    val KEY_MAX_TOKENS = intPreferencesKey("max_tokens")
    val KEY_TEMPERATURE = floatPreferencesKey("temperature")
    val KEY_TOP_P = floatPreferencesKey("top_p")
    val KEY_TOP_K = intPreferencesKey("top_k")
    val KEY_REPEAT_PENALTY = floatPreferencesKey("repeat_penalty")
    val KEY_ENABLE_THINKING = booleanPreferencesKey("enable_thinking")
    val KEY_INCLUDE_MEMORY = booleanPreferencesKey("include_memory")
    val KEY_WEB_SEARCH_ENABLED = booleanPreferencesKey("web_search_enabled")
    val KEY_BRAVE_API_KEY = stringPreferencesKey("brave_api_key")

    fun fromPreferences(prefs: Preferences): AppSettings {
        val activeModel = VerifiedModelCatalog.byWireId(prefs[KEY_ACTIVE_MODEL]).id
        val nCtx = (prefs[KEY_CONTEXT] ?: 1024).coerceIn(256, 4096)
        val nBatch = (prefs[KEY_BATCH] ?: 256).coerceIn(32, minOf(512, nCtx))
        return AppSettings(
            themeMode = AppThemeMode.fromWire(prefs[KEY_THEME]),
            language = AppLanguage.fromTag(prefs[KEY_LANGUAGE]),
            inference = InferenceSettings(
                activeModelId = activeModel,
                nThreads = (prefs[KEY_THREADS] ?: 4).coerceIn(1, 8),
                nContext = nCtx,
                nBatch = nBatch,
                maxTokens = (prefs[KEY_MAX_TOKENS] ?: 512).coerceIn(64, 2048),
                temperature = (prefs[KEY_TEMPERATURE] ?: 0.6f).coerceIn(0.0f, 1.5f),
                topP = (prefs[KEY_TOP_P] ?: 0.95f).coerceIn(0.1f, 1.0f),
                topK = (prefs[KEY_TOP_K] ?: 40).coerceIn(1, 100),
                repeatPenalty = (prefs[KEY_REPEAT_PENALTY] ?: 1.1f).coerceIn(1.0f, 1.5f),
                enableThinking = prefs[KEY_ENABLE_THINKING] ?: false,
                includeMemoryInPrompt = prefs[KEY_INCLUDE_MEMORY] ?: true
            ),
            webSearchEnabled = prefs[KEY_WEB_SEARCH_ENABLED] ?: false,
            braveSearchApiKey = prefs[KEY_BRAVE_API_KEY].orEmpty()
        )
    }
}

class SettingsRepository(private val context: Context) {
    val settings: Flow<AppSettings> = context.solsonSettingsDataStore.data.map { prefs ->
        SettingsPreferencesMapper.fromPreferences(prefs)
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.solsonSettingsDataStore.edit { it[SettingsPreferencesMapper.KEY_THEME] = mode.wireValue }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.solsonSettingsDataStore.edit { it[SettingsPreferencesMapper.KEY_LANGUAGE] = language.tag }
    }

    suspend fun setActiveModel(modelId: ModelId) {
        context.solsonSettingsDataStore.edit { it[SettingsPreferencesMapper.KEY_ACTIVE_MODEL] = modelId.wireId }
    }

    suspend fun updateInferenceSettings(transform: (InferenceSettings) -> InferenceSettings) {
        context.solsonSettingsDataStore.edit { prefs ->
            val current = SettingsPreferencesMapper.fromPreferences(prefs).inference
            val updated = transform(current)
            prefs[SettingsPreferencesMapper.KEY_ACTIVE_MODEL] = updated.activeModelId.wireId
            prefs[SettingsPreferencesMapper.KEY_THREADS] = updated.nThreads.coerceIn(1, 8)
            val safeCtx = updated.nContext.coerceIn(256, 4096)
            prefs[SettingsPreferencesMapper.KEY_CONTEXT] = safeCtx
            prefs[SettingsPreferencesMapper.KEY_BATCH] = updated.nBatch.coerceIn(32, minOf(512, safeCtx))
            prefs[SettingsPreferencesMapper.KEY_MAX_TOKENS] = updated.maxTokens.coerceIn(64, 2048)
            prefs[SettingsPreferencesMapper.KEY_TEMPERATURE] = updated.temperature.coerceIn(0.0f, 1.5f)
            prefs[SettingsPreferencesMapper.KEY_TOP_P] = updated.topP.coerceIn(0.1f, 1.0f)
            prefs[SettingsPreferencesMapper.KEY_TOP_K] = updated.topK.coerceIn(1, 100)
            prefs[SettingsPreferencesMapper.KEY_REPEAT_PENALTY] = updated.repeatPenalty.coerceIn(1.0f, 1.5f)
            prefs[SettingsPreferencesMapper.KEY_ENABLE_THINKING] = updated.enableThinking
            prefs[SettingsPreferencesMapper.KEY_INCLUDE_MEMORY] = updated.includeMemoryInPrompt
        }
    }

    suspend fun applyRmx3834SafePreset() {
        updateInferenceSettings { current ->
            current.copy(
                nThreads = 4,
                nContext = 1024,
                nBatch = 256,
                maxTokens = 512,
                temperature = 0.6f,
                topP = 0.95f,
                topK = 40,
                repeatPenalty = 1.1f,
                enableThinking = false
            )
        }
    }

    suspend fun setWebSearchEnabled(enabled: Boolean) {
        context.solsonSettingsDataStore.edit { it[SettingsPreferencesMapper.KEY_WEB_SEARCH_ENABLED] = enabled }
    }

    suspend fun setBraveSearchApiKey(apiKey: String) {
        context.solsonSettingsDataStore.edit { it[SettingsPreferencesMapper.KEY_BRAVE_API_KEY] = apiKey.trim() }
    }
}
