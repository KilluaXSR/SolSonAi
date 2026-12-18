package com.solson.core.settings

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.solson.core.model.AppLanguage
import com.solson.core.model.AppThemeMode
import com.solson.core.model.ModelId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SettingsMappingTest {

    @Test
    fun `empty preferences yield RMX3834 safe defaults`() {
        val settings = SettingsPreferencesMapper.fromPreferences(emptyPreferences())
        assertEquals(AppThemeMode.SYSTEM, settings.themeMode)
        assertEquals(AppLanguage.EN, settings.language)
        assertEquals(ModelId.N1, settings.inference.activeModelId)
        assertEquals(4, settings.inference.nThreads)
        assertEquals(1024, settings.inference.nContext)
        assertEquals(256, settings.inference.nBatch)
        assertFalse(settings.inference.enableThinking)
    }

    @Test
    fun `out-of-range preferences are clamped safely`() {
        val prefs = mutablePreferencesOf(
            SettingsPreferencesMapper.KEY_THREADS to 99,
            SettingsPreferencesMapper.KEY_CONTEXT to 128,
            SettingsPreferencesMapper.KEY_BATCH to 1024,
            SettingsPreferencesMapper.KEY_ACTIVE_MODEL to ModelId.N2.wireId
        )
        val settings = SettingsPreferencesMapper.fromPreferences(prefs)
        assertEquals(ModelId.N2, settings.inference.activeModelId)
        assertEquals(8, settings.inference.nThreads)
        assertEquals(256, settings.inference.nContext)
        assertEquals(256, settings.inference.nBatch)
    }
}
