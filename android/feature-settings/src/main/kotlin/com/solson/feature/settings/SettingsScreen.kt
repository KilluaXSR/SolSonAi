package com.solson.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.solson.core.localization.R
import com.solson.core.model.AppLanguage
import com.solson.core.model.AppThemeMode
import com.solson.core.model.InferenceSettings
import com.solson.core.model.ModelState
import com.solson.core.settings.AppSettings
import com.solson.core.ui.LocalSolSonPalette
import com.solson.core.ui.MetallicCard
import com.solson.core.ui.SolSonTopBar
import com.solson.inference.api.BenchmarkResult
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    models: List<ModelState>,
    benchmarkRunning: Boolean,
    benchmarkResult: BenchmarkResult?,
    onBackClick: () -> Unit,
    onOpenModelManager: () -> Unit,
    onThemeChange: (AppThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onInferenceChange: ((InferenceSettings) -> InferenceSettings) -> Unit,
    onApplyRmxPreset: () -> Unit,
    onRunBenchmark: () -> Unit,
    onWebSearchToggle: (Boolean) -> Unit,
    onBraveKeySave: (String) -> Unit
) {
    val palette = LocalSolSonPalette.current
    var braveKeyDraft by remember(settings.braveSearchApiKey) {
        mutableStateOf(settings.braveSearchApiKey)
    }
    val activeModelState = models.firstOrNull { it.spec.id == settings.inference.activeModelId }

    Scaffold(
        containerColor = palette.backgroundCanvas,
        topBar = {
            SolSonTopBar(
                title = stringResource(R.string.settings_title),
                isRootScreen = false,
                onMenuOrBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.backgroundCanvas)
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MetallicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.nav_models),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary
                        )
                        val activeLabel = activeModelState?.let {
                            "${it.spec.shortCode} • ${it.spec.displayName} (${if (it.isReady) "Ready" else it.status.name})"
                        } ?: settings.inference.activeModelId.name
                        Text(
                            text = activeLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                        Button(
                            onClick = onOpenModelManager,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentSilver,
                                contentColor = palette.backgroundCanvas
                            )
                        ) {
                            Text(stringResource(R.string.chat_open_models))
                        }
                    }
                }
            }

            item {
                MetallicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.settings_section_appearance),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = stringResource(R.string.settings_theme_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = settings.themeMode == AppThemeMode.SYSTEM,
                                onClick = { onThemeChange(AppThemeMode.SYSTEM) },
                                label = { Text(stringResource(R.string.settings_theme_system)) }
                            )
                            FilterChip(
                                selected = settings.themeMode == AppThemeMode.LIGHT,
                                onClick = { onThemeChange(AppThemeMode.LIGHT) },
                                label = { Text(stringResource(R.string.settings_theme_light)) }
                            )
                            FilterChip(
                                selected = settings.themeMode == AppThemeMode.DARK,
                                onClick = { onThemeChange(AppThemeMode.DARK) },
                                label = { Text(stringResource(R.string.settings_theme_dark)) }
                            )
                        }

                        Text(
                            text = stringResource(R.string.settings_language_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = settings.language == AppLanguage.EN,
                                onClick = { onLanguageChange(AppLanguage.EN) },
                                label = { Text(stringResource(R.string.settings_lang_en)) }
                            )
                            FilterChip(
                                selected = settings.language == AppLanguage.AR,
                                onClick = { onLanguageChange(AppLanguage.AR) },
                                label = { Text(stringResource(R.string.settings_lang_ar)) }
                            )
                        }
                    }
                }
            }

            item {
                MetallicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.settings_section_inference),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary
                        )
                        OutlinedButton(onClick = onApplyRmxPreset) {
                            Text(stringResource(R.string.settings_preset_rmx))
                        }

                        Text(
                            text = stringResource(R.string.settings_threads, settings.inference.nThreads),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary
                        )
                        Slider(
                            value = settings.inference.nThreads.toFloat(),
                            onValueChange = { v -> onInferenceChange { it.copy(nThreads = v.roundToInt()) } },
                            valueRange = 1f..8f,
                            steps = 6
                        )

                        Text(
                            text = stringResource(R.string.settings_context, settings.inference.nContext),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary
                        )
                        Slider(
                            value = settings.inference.nContext.toFloat(),
                            onValueChange = { v ->
                                val rounded = ((v / 256f).roundToInt() * 256).coerceIn(512, 4096)
                                onInferenceChange { it.copy(nContext = rounded) }
                            },
                            valueRange = 512f..4096f,
                            steps = 13
                        )

                        Text(
                            text = stringResource(R.string.settings_batch, settings.inference.nBatch),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary
                        )
                        Slider(
                            value = settings.inference.nBatch.toFloat(),
                            onValueChange = { v ->
                                val rounded = ((v / 32f).roundToInt() * 32).coerceIn(32, minOf(512, settings.inference.nContext))
                                onInferenceChange { it.copy(nBatch = rounded) }
                            },
                            valueRange = 32f..512f
                        )

                        Text(
                            text = stringResource(R.string.settings_max_tokens, settings.inference.maxTokens),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary
                        )
                        Slider(
                            value = settings.inference.maxTokens.toFloat(),
                            onValueChange = { v ->
                                val rounded = ((v / 64f).roundToInt() * 64).coerceIn(64, 2048)
                                onInferenceChange { it.copy(maxTokens = rounded) }
                            },
                            valueRange = 64f..2048f
                        )

                        Text(
                            text = stringResource(R.string.settings_temperature, settings.inference.temperature),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary
                        )
                        Slider(
                            value = settings.inference.temperature,
                            onValueChange = { v -> onInferenceChange { it.copy(temperature = v) } },
                            valueRange = 0.0f..1.2f
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_thinking_toggle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = settings.inference.enableThinking,
                                onCheckedChange = { checked ->
                                    onInferenceChange { it.copy(enableThinking = checked) }
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_memory_toggle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = settings.inference.includeMemoryInPrompt,
                                onCheckedChange = { checked ->
                                    onInferenceChange { it.copy(includeMemoryInPrompt = checked) }
                                }
                            )
                        }

                        Button(
                            onClick = onRunBenchmark,
                            enabled = !benchmarkRunning && activeModelState?.isReady == true
                        ) {
                            Text(
                                stringResource(
                                    if (benchmarkRunning) R.string.settings_benchmark_running
                                    else R.string.settings_benchmark_run
                                )
                            )
                        }

                        if (benchmarkResult != null) {
                            val summary = if (benchmarkResult.success) {
                                String.format(
                                    Locale.US,
                                    "Load: %d ms | Prompt: %.1f tok/s | Decode: %.1f tok/s\n%s (%s)",
                                    benchmarkResult.loadMs,
                                    benchmarkResult.promptTokensPerSec,
                                    benchmarkResult.generateTokensPerSec,
                                    benchmarkResult.modelDescription,
                                    benchmarkResult.backendDescription
                                )
                            } else {
                                benchmarkResult.error ?: "Benchmark failed"
                            }
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (benchmarkResult.success) palette.successInk else palette.dangerInk
                            )
                        }
                    }
                }
            }

            item {
                MetallicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.settings_section_search),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_search_enable),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = settings.webSearchEnabled,
                                onCheckedChange = onWebSearchToggle
                            )
                        }
                        OutlinedTextField(
                            value = braveKeyDraft,
                            onValueChange = { braveKeyDraft = it },
                            label = { Text(stringResource(R.string.settings_brave_key)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(onClick = { onBraveKeySave(braveKeyDraft) }) {
                            Text(stringResource(R.string.chat_save))
                        }
                    }
                }
            }

            item {
                MetallicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.settings_section_privacy),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = stringResource(R.string.settings_privacy_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
