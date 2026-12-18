package com.solson.feature.modelmanager

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.solson.core.localization.LocaleController
import com.solson.core.localization.R
import com.solson.core.model.ModelDownloadStatus
import com.solson.core.model.ModelId
import com.solson.core.model.ModelState
import com.solson.core.ui.LocalSolSonPalette
import com.solson.core.ui.MetallicCard
import com.solson.core.ui.SolSonTopBar

@Composable
fun ModelManagerScreen(
    models: List<ModelState>,
    activeModelId: ModelId,
    availableStorageBytes: Long,
    estimatedFreeRamMb: Long,
    onBackClick: () -> Unit,
    onDownloadClick: (ModelId) -> Unit,
    onPauseClick: (ModelId) -> Unit,
    onCancelClick: (ModelId) -> Unit,
    onDeleteClick: (ModelId) -> Unit,
    onSelectActive: (ModelId) -> Unit,
    onImportLocalGguf: (ModelId, Uri) -> Unit,
    onReconcile: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalSolSonPalette.current
    var pendingImportSlot by remember { mutableStateOf<ModelId?>(null) }
    var pendingDownloadSlot by remember { mutableStateOf<ModelId?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        val slot = pendingDownloadSlot
        pendingDownloadSlot = null
        if (slot != null) {
            onDownloadClick(slot)
        }
    }

    val triggerDownload: (ModelId) -> Unit = { id ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingDownloadSlot = id
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onDownloadClick(id)
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val slot = pendingImportSlot
        if (uri != null && slot != null) {
            onImportLocalGguf(slot, uri)
        }
        pendingImportSlot = null
    }

    LaunchedEffect(Unit) {
        onReconcile()
    }

    Scaffold(
        containerColor = palette.backgroundCanvas,
        topBar = {
            SolSonTopBar(
                title = stringResource(R.string.models_title),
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
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.models_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = stringResource(R.string.models_ram_policy),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                        Text(
                            text = stringResource(R.string.models_import_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.models_free_storage,
                                LocaleController.formatBytes(availableStorageBytes)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.chromeHighlight
                        )
                        Text(
                            text = stringResource(R.string.models_free_ram, estimatedFreeRamMb.toString()),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.chromeHighlight
                        )
                    }
                }
            }

            items(models, key = { it.spec.id.wireId }) { state ->
                val isActive = state.spec.id == activeModelId
                ModelCard(
                    state = state,
                    isActive = isActive,
                    onDownloadClick = { triggerDownload(state.spec.id) },
                    onPauseClick = { onPauseClick(state.spec.id) },
                    onCancelClick = { onCancelClick(state.spec.id) },
                    onDeleteClick = { onDeleteClick(state.spec.id) },
                    onSelectActive = { onSelectActive(state.spec.id) },
                    onImportClick = {
                        pendingImportSlot = state.spec.id
                        picker.launch(arrayOf("*/*"))
                    }
                )
            }
        }
    }
}

@Composable
private fun ModelCard(
    state: ModelState,
    isActive: Boolean,
    onDownloadClick: () -> Unit,
    onPauseClick: () -> Unit,
    onCancelClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onSelectActive: () -> Unit,
    onImportClick: () -> Unit
) {
    val palette = LocalSolSonPalette.current
    val statusText = when (state.status) {
        ModelDownloadStatus.NOT_DOWNLOADED -> stringResource(R.string.models_status_not_downloaded)
        ModelDownloadStatus.QUEUED -> stringResource(R.string.models_status_queued)
        ModelDownloadStatus.DOWNLOADING -> stringResource(R.string.models_status_downloading)
        ModelDownloadStatus.PAUSED -> stringResource(R.string.models_status_paused)
        ModelDownloadStatus.VERIFYING -> stringResource(R.string.models_status_verifying)
        ModelDownloadStatus.READY -> stringResource(R.string.models_status_ready)
        ModelDownloadStatus.FAILED -> stringResource(R.string.models_status_failed)
    }

    MetallicCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${state.spec.shortCode} • ${state.spec.displayName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = when (state.status) {
                        ModelDownloadStatus.READY -> palette.successInk
                        ModelDownloadStatus.FAILED -> palette.dangerInk
                        ModelDownloadStatus.DOWNLOADING -> palette.chromeHighlight
                        else -> palette.inkSecondary
                    }
                )
            }

            Text(
                text = stringResource(
                    R.string.models_quant_label,
                    state.spec.quantization,
                    state.spec.parameterLabel
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )

            Text(
                text = "File: ${state.spec.fileName} • ${
                    stringResource(
                        R.string.models_size_label,
                        LocaleController.formatBytes(state.spec.expectedSizeBytes)
                    )
                }",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )

            Text(
                text = stringResource(R.string.models_sha_label, state.spec.expectedSha256.take(16) + "..."),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = palette.inkSecondary
            )

            if (state.status == ModelDownloadStatus.DOWNLOADING ||
                state.status == ModelDownloadStatus.PAUSED ||
                state.status == ModelDownloadStatus.VERIFYING
            ) {
                LinearProgressIndicator(
                    progress = { state.progressFraction },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "${LocaleController.formatBytes(state.downloadedBytes)} / ${
                        LocaleController.formatBytes(state.totalBytes)
                    } (${(state.progressFraction * 100).toInt()}%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary
                )
            }

            if (!state.errorReason.isNullOrBlank()) {
                Text(
                    text = state.errorReason!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.dangerInk
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (state.status) {
                    ModelDownloadStatus.NOT_DOWNLOADED -> {
                        Button(
                            onClick = onDownloadClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentSilver,
                                contentColor = palette.backgroundCanvas
                            )
                        ) {
                            Text(stringResource(R.string.models_btn_download))
                        }
                        OutlinedButton(onClick = onImportClick) {
                            Text(stringResource(R.string.models_btn_import_local))
                        }
                    }
                    ModelDownloadStatus.QUEUED,
                    ModelDownloadStatus.DOWNLOADING -> {
                        OutlinedButton(onClick = onPauseClick) {
                            Text(stringResource(R.string.models_btn_pause))
                        }
                        OutlinedButton(onClick = onCancelClick) {
                            Text(stringResource(R.string.models_btn_cancel))
                        }
                    }
                    ModelDownloadStatus.PAUSED -> {
                        Button(onClick = onDownloadClick) {
                            Text(stringResource(R.string.models_btn_resume))
                        }
                        OutlinedButton(onClick = onCancelClick) {
                            Text(stringResource(R.string.models_btn_cancel))
                        }
                    }
                    ModelDownloadStatus.FAILED -> {
                        Button(onClick = onDownloadClick) {
                            Text(stringResource(R.string.models_btn_retry))
                        }
                        OutlinedButton(onClick = onImportClick) {
                            Text(stringResource(R.string.models_btn_import_local))
                        }
                    }
                    ModelDownloadStatus.VERIFYING -> {
                        Text(
                            text = stringResource(R.string.models_status_verifying),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.chromeHighlight
                        )
                    }
                    ModelDownloadStatus.READY -> {
                        if (isActive) {
                            Button(
                                onClick = {},
                                enabled = false
                            ) {
                                Text(stringResource(R.string.models_btn_active))
                            }
                        } else {
                            Button(onClick = onSelectActive) {
                                Text(stringResource(R.string.models_btn_activate))
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        OutlinedButton(onClick = onDeleteClick) {
                            Text(stringResource(R.string.models_btn_delete), color = palette.dangerInk)
                        }
                    }
                }
            }
        }
    }
}
