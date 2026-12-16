package com.example.ui.screens.reels

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.RgbFilter
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraPurpleHighlight
import com.example.ui.theme.NexoraPurplePrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

enum class PhotoFilterPreset(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    NOIR("Noir"),
    WARM("Warm"),
    CYBER("Cyber"),
    MATTE("Matte")
}

enum class PhotoAspectOption(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    REELS("9:16", 9f / 16f),
    SQUARE("1:1", 1f),
    PORTRAIT("4:5", 4f / 5f)
}

@Composable
fun PhotoEditorDialog(
    sourceUri: Uri,
    onDismiss: () -> Unit,
    onExported: (File) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var selectedFilter by remember { mutableStateOf(PhotoFilterPreset.ORIGINAL) }
    var selectedAspect by remember { mutableStateOf(PhotoAspectOption.ORIGINAL) }
    var brightness by remember { mutableFloatStateOf(0f) } // -60..60
    var contrast by remember { mutableFloatStateOf(1f) }   // 0.6..1.5
    var overlayText by remember { mutableStateOf("") }
    var overlayColor by remember { mutableStateOf(Color.White) }
    var isExporting by remember { mutableStateOf(false) }

    LaunchedEffect(sourceUri) {
        baseBitmap = withContext(Dispatchers.IO) {
            decodeScaledBitmap(context, sourceUri, maxDim = 1280)
        }
    }

    val previewBitmap = remember(
        baseBitmap, rotationDegrees, selectedFilter, selectedAspect, brightness, contrast, overlayText, overlayColor
    ) {
        baseBitmap?.let { src ->
            renderEditedBitmap(
                source = src,
                rotationDegrees = rotationDegrees,
                aspectRatio = selectedAspect.ratio,
                filter = selectedFilter,
                brightness = brightness,
                contrast = contrast,
                overlayText = overlayText,
                overlayColorArgb = overlayColor.toArgb()
            )
        }
    }

    Dialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070512)),
            color = Color(0xFF070512)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { if (!isExporting) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close photo editor", tint = Color.White)
                    }
                    Text(
                        text = "Photo Studio Editor",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = {
                            val bmp = previewBitmap ?: return@Button
                            isExporting = true
                            scope.launch {
                                val outFile = withContext(Dispatchers.IO) {
                                    val file = File(context.cacheDir, "nx_photo_${System.currentTimeMillis()}.jpg")
                                    FileOutputStream(file).use { fos ->
                                        bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                                    }
                                    file
                                }
                                isExporting = false
                                onExported(outFile)
                            }
                        },
                        enabled = !isExporting && previewBitmap != null,
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        modifier = Modifier.testTag("photo_editor_save_btn")
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Use Photo", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF110D22)),
                    contentAlignment = Alignment.Center
                ) {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "Edited Photo Preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CircularProgressIndicator(color = NexoraPurpleHighlight)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Rotate & Aspect Ratio Crop
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { rotationDegrees = (rotationDegrees + 90) % 360 },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.RotateRight, contentDescription = "Rotate 90", tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Rotate", color = Color.White, fontSize = 12.sp)
                        }
                        PhotoAspectOption.entries.forEach { aspect ->
                            val selected = selectedAspect == aspect
                            Surface(
                                onClick = { selectedAspect = aspect },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) NexoraPurplePrimary else Color(0xFF1D1636)
                            ) {
                                Text(
                                    text = aspect.label,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    // Filter Presets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PhotoFilterPreset.entries.forEach { preset ->
                            val selected = selectedFilter == preset
                            Surface(
                                onClick = { selectedFilter = preset },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) NexoraPurpleHighlight else Color(0xFF1D1636)
                            ) {
                                Text(
                                    text = preset.label,
                                    color = if (selected) Color.Black else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    // Brightness & Contrast
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Brightness (${brightness.toInt()})", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                            Slider(value = brightness, onValueChange = { brightness = it }, valueRange = -60f..60f)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Contrast (${String.format(Locale.US, "%.1f", contrast)})", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                            Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.6f..1.5f)
                        }
                    }

                    // Text Sticker Overlay + Colors
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = overlayText,
                            onValueChange = { if (it.length <= 50) overlayText = it },
                            placeholder = { Text("Add sticker text on photo...", color = Color.Gray, fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        listOf(Color.White, Color(0xFFC084FC), Color(0xFFFBBF24), Color(0xFF38BDF8)).forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(
                                        width = if (overlayColor == col) 2.dp else 0.dp,
                                        color = Color.Black,
                                        shape = CircleShape
                                    )
                                    .clickable { overlayColor = col }
                            )
                        }
                    }
                }
            }
        }
    }
}

enum class VideoFilterOption(val label: String) {
    NORMAL("Normal"),
    GRAYSCALE("B&W Noir"),
    CONTRAST("Punch Contrast")
}

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorDialog(
    sourceUri: Uri,
    onDismiss: () -> Unit,
    onExported: (File) -> Unit
) {
    val context = LocalContext.current

    var durationSec by remember { mutableFloatStateOf(15f) }
    var trimRange by remember { mutableStateOf(0f..15f) }
    var muteAudio by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(VideoFilterOption.NORMAL) }
    var exportProgress by remember { mutableStateOf<Float?>(null) }
    var exportError by remember { mutableStateOf<String?>(null) }
    var activeTransformer by remember { mutableStateOf<Transformer?>(null) }

    val exoPlayer = remember(sourceUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(sourceUri))
            repeatMode = Player.REPEAT_MODE_ALL
            prepare()
            playWhenReady = true
        }
    }

    LaunchedEffect(sourceUri) {
        val secs = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(context, sourceUri)
                val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 15000L
                (durMs / 1000f).coerceIn(2f, 180f)
            }.getOrDefault(15f).also {
                runCatching { retriever.release() }
            }
        }
        durationSec = secs
        trimRange = 0f..secs.coerceAtMost(60f)
    }

    LaunchedEffect(muteAudio) {
        exoPlayer.volume = if (muteAudio) 0f else 1f
    }

    LaunchedEffect(exportProgress) {
        val transformer = activeTransformer ?: return@LaunchedEffect
        val holder = ProgressHolder()
        while (exportProgress != null) {
            val state = transformer.getProgress(holder)
            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                exportProgress = (holder.progress / 100f).coerceIn(0f, 1f)
            }
            delay(200L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeTransformer?.cancel() }
            exoPlayer.release()
        }
    }

    Dialog(
        onDismissRequest = {
            if (exportProgress == null) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070512)),
            color = Color(0xFF070512)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        runCatching { activeTransformer?.cancel() }
                        exportProgress = null
                        onDismiss()
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Close video editor", tint = Color.White)
                    }
                    Text(
                        text = "Reels Video Editor",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = {
                            exportError = null
                            exportProgress = 0.05f
                            val outFile = File(context.cacheDir, "nx_reel_${System.currentTimeMillis()}.mp4")
                            val startMs = (trimRange.start * 1000L).toLong().coerceAtLeast(0L)
                            val endMs = (trimRange.endInclusive * 1000L).toLong().coerceAtLeast(startMs + 1000L)

                            val clippedItem = MediaItem.Builder()
                                .setUri(sourceUri)
                                .setClippingConfiguration(
                                    MediaItem.ClippingConfiguration.Builder()
                                        .setStartPositionMs(startMs)
                                        .setEndPositionMs(endMs)
                                        .build()
                                )
                                .build()

                            val videoEffects = mutableListOf<Effect>()
                            when (selectedFilter) {
                                VideoFilterOption.NORMAL -> Unit
                                VideoFilterOption.GRAYSCALE -> videoEffects.add(RgbFilter.createGrayscaleFilter())
                                VideoFilterOption.CONTRAST -> videoEffects.add(Contrast(0.35f))
                            }

                            val editedMediaItem = EditedMediaItem.Builder(clippedItem)
                                .setRemoveAudio(muteAudio)
                                .setEffects(Effects(emptyList(), videoEffects))
                                .build()

                            val transformer = Transformer.Builder(context)
                                .addListener(object : Transformer.Listener {
                                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                        exportProgress = null
                                        activeTransformer = null
                                        onExported(outFile)
                                    }

                                    override fun onError(
                                        composition: Composition,
                                        exportResult: ExportResult,
                                        exportException: ExportException
                                    ) {
                                        exportProgress = null
                                        activeTransformer = null
                                        exportError = exportException.localizedMessage ?: "Video export failed"
                                    }
                                })
                                .build()

                            activeTransformer = transformer
                            transformer.start(editedMediaItem, outFile.absolutePath)
                        },
                        enabled = exportProgress == null,
                        colors = ButtonDefaults.buttonColors(containerColor = NexoraPurplePrimary),
                        modifier = Modifier.testTag("video_editor_export_btn")
                    ) {
                        Text("Export Clip", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                // Live Video Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                                layoutParams = FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (exportProgress != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                CircularProgressIndicator(color = NexoraPurpleHighlight)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Rendering Edited Reel (${((exportProgress ?: 0f) * 100).toInt()}%)...",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { exportProgress ?: 0f },
                                    modifier = Modifier.fillMaxWidth(0.75f),
                                    color = NexoraPurpleHighlight
                                )
                            }
                        }
                    }
                }

                // Video Trim Range & Audio/Filter Controls
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Trim Clip: ${String.format(Locale.US, "%.1fs", trimRange.start)} - ${String.format(Locale.US, "%.1fs", trimRange.endInclusive)}",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Total ${String.format(Locale.US, "%.1fs", durationSec)}",
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                    }

                    RangeSlider(
                        value = trimRange,
                        onValueChange = { next ->
                            if (next.endInclusive - next.start >= 1f) {
                                trimRange = next
                            }
                        },
                        valueRange = 0f..durationSec.coerceAtLeast(2f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VideoFilterOption.entries.forEach { opt ->
                                val selected = selectedFilter == opt
                                Surface(
                                    onClick = { selectedFilter = opt },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) NexoraPurplePrimary else Color(0xFF1D1636)
                                ) {
                                    Text(
                                        text = opt.label,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (muteAudio) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                contentDescription = "Mute audio",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Switch(checked = muteAudio, onCheckedChange = { muteAudio = it })
                        }
                    }

                    exportError?.let { err ->
                        Text(text = err, color = NexoraErrorRed, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    return runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
        val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
        if (scale < 1f) {
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).toInt().coerceAtLeast(1),
                (raw.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else raw
    }.getOrNull()
}

private fun renderEditedBitmap(
    source: Bitmap,
    rotationDegrees: Int,
    aspectRatio: Float?,
    filter: PhotoFilterPreset,
    brightness: Float,
    contrast: Float,
    overlayText: String,
    overlayColorArgb: Int
): Bitmap {
    val rotated = if (rotationDegrees % 360 != 0) {
        val m = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
    } else source

    val cropped = if (aspectRatio != null) {
        val currentRatio = rotated.width.toFloat() / rotated.height.toFloat()
        if (currentRatio > aspectRatio) {
            val targetW = (rotated.height * aspectRatio).toInt().coerceIn(1, rotated.width)
            val x = ((rotated.width - targetW) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(rotated, x, 0, targetW, rotated.height)
        } else {
            val targetH = (rotated.width / aspectRatio).toInt().coerceIn(1, rotated.height)
            val y = ((rotated.height - targetH) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(rotated, 0, y, rotated.width, targetH)
        }
    } else rotated

    val output = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(output)

    val cm = ColorMatrix()
    when (filter) {
        PhotoFilterPreset.ORIGINAL -> Unit
        PhotoFilterPreset.VIVID -> cm.setSaturation(1.45f)
        PhotoFilterPreset.NOIR -> cm.setSaturation(0f)
        PhotoFilterPreset.WARM -> cm.setScale(1.12f, 1.03f, 0.88f, 1f)
        PhotoFilterPreset.CYBER -> cm.setScale(0.95f, 1.08f, 1.24f, 1f)
        PhotoFilterPreset.MATTE -> {
            cm.setSaturation(0.78f)
        }
    }

    val translate = (-0.5f * contrast + 0.5f) * 255f + brightness
    val adjust = ColorMatrix(
        floatArrayOf(
            contrast, 0f, 0f, 0f, translate,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        )
    )
    cm.postConcat(adjust)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(cm)
    }
    canvas.drawBitmap(cropped, 0f, 0f, paint)

    if (overlayText.isNotBlank()) {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = overlayColorArgb
            textSize = (output.width * 0.065f).coerceIn(28f, 92f)
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            setShadowLayer(8f, 0f, 3f, android.graphics.Color.BLACK)
        }
        canvas.drawText(
            overlayText,
            output.width / 2f,
            output.height * 0.86f,
            textPaint
        )
    }

    return output
}
