package com.solson.feature.media

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.solson.core.localization.R
import com.solson.core.ui.LocalSolSonPalette
import com.solson.core.ui.MetallicCard
import com.solson.core.ui.SolSonTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MediaItemEntry(
    val uri: Uri,
    val label: String
)

@Composable
fun MediaLibraryScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalSolSonPalette.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<MediaItemEntry>>(emptyList()) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 24)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val picked = uris.mapIndexed { idx, uri ->
                MediaItemEntry(uri = uri, label = uri.lastPathSegment ?: "Image ${idx + 1}")
            }
            items = (picked + items).distinctBy { it.uri }
            permissionMessage = null
        }
    }

    val readPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionMessage = null
            scope.launch {
                items = loadDeviceGallery(context)
            }
        } else {
            permissionMessage = context.getString(R.string.media_permission_needed)
        }
    }

    Scaffold(
        containerColor = palette.backgroundCanvas,
        topBar = {
            SolSonTopBar(
                title = stringResource(R.string.media_title),
                isRootScreen = false,
                onMenuOrBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.backgroundCanvas)
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetallicCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.media_honest_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentSilver,
                                contentColor = palette.backgroundCanvas
                            )
                        ) {
                            Text(stringResource(R.string.media_pick_photos))
                        }
                        OutlinedButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    readPermission
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    scope.launch {
                                        items = loadDeviceGallery(context)
                                    }
                                } else {
                                    permissionLauncher.launch(readPermission)
                                }
                            }
                        ) {
                            Text(stringResource(R.string.media_scan_device))
                        }
                    }
                    if (!permissionMessage.isNullOrBlank()) {
                        Text(
                            text = permissionMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.warningInk
                        )
                    }
                }
            }

            if (items.isEmpty()) {
                MetallicCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.media_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(items, key = { it.uri.toString() }) { entry ->
                        MediaThumbnailTile(entry = entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaThumbnailTile(entry: MediaItemEntry) {
    val context = LocalContext.current
    val palette = LocalSolSonPalette.current
    val thumb by produceState<Bitmap?>(initialValue = null, entry.uri) {
        val loadedThumbnail = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.loadThumbnail(entry.uri, Size(256, 256), null)
            }.getOrNull()
        }
        value = loadedThumbnail
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.plateSecondary)
    ) {
        val bmp = thumb
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = entry.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )
        }
        Text(
            text = entry.label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(6.dp)
        )
    }
}

private suspend fun loadDeviceGallery(context: Context): List<MediaItemEntry> = withContext(Dispatchers.IO) {
    val out = mutableListOf<MediaItemEntry>()
    val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DISPLAY_NAME
    )
    runCatching {
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            var count = 0
            while (cursor.moveToNext() && count < 48) {
                val id = cursor.getLong(idCol)
                val name = cursor.getString(nameCol) ?: "Photo"
                val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                out += MediaItemEntry(uri = uri, label = name)
                count++
            }
        }
    }
    out
}
