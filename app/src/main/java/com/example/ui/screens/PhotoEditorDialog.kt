package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

private enum class PhotoFilterPreset(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    WARM("Warm"),
    COOL("Cool"),
    BW("B&W"),
    NOIR("Noir"),
    FADE("Fade"),
    EMERALD("Emerald")
}

private enum class EditorTab(val label: String) {
    FILTERS("Filters"),
    ADJUST("Adjust"),
    CROP("Transform")
}

@Composable
fun PhotoEditorDialog(
    imageFile: File,
    onDismiss: () -> Unit,
    onSaveCopy: (ByteArray) -> Unit
) {
    val scope = rememberCoroutineScope()
    var previewBitmap by remember(imageFile.absolutePath) { mutableStateOf<Bitmap?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    var activeTab by remember { mutableStateOf(EditorTab.FILTERS) }
    var preset by remember { mutableStateOf(PhotoFilterPreset.ORIGINAL) }
    var brightness by remember { mutableFloatStateOf(0f) }   // -60f..60f
    var contrast by remember { mutableFloatStateOf(1f) }     // 0.6f..1.6f
    var saturation by remember { mutableFloatStateOf(1f) }   // 0f..2f
    var warmth by remember { mutableFloatStateOf(0f) }       // -40f..40f
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var flipH by remember { mutableStateOf(false) }

    LaunchedEffect(imageFile.absolutePath) {
        previewBitmap = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(imageFile.absolutePath, opts)
                var sample = 1
                while (opts.outWidth / sample > 1280 || opts.outHeight / sample > 1280) {
                    sample *= 2
                }
                BitmapFactory.decodeFile(imageFile.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            }.getOrNull()
        }
    }

    val colorMatrixArray = remember(preset, brightness, contrast, saturation, warmth) {
        buildEditColorMatrix(preset, brightness, contrast, saturation, warmth).array
    }

    val composeColorFilter = remember(colorMatrixArray) {
        ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(colorMatrixArray))
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E0E0F))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Editor Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss, enabled = !isSaving) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = Color.White)
                }
                Text(
                    text = "Edit photo",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            preset = PhotoFilterPreset.ORIGINAL
                            brightness = 0f
                            contrast = 1f
                            saturation = 1f
                            warmth = 0f
                            rotationDeg = 0f
                            flipH = false
                        }
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = Color.White.copy(alpha = 0.85f))
                    }
                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            isSaving = true
                            scope.launch {
                                val bytes = withContext(Dispatchers.IO) {
                                    renderEditedJpeg(
                                        imageFile = imageFile,
                                        preset = preset,
                                        brightness = brightness,
                                        contrast = contrast,
                                        saturation = saturation,
                                        warmth = warmth,
                                        rotationDeg = rotationDeg,
                                        flipH = flipH
                                    )
                                }
                                isSaving = false
                                if (bytes != null) {
                                    onSaveCopy(bytes)
                                    onDismiss()
                                }
                            }
                        },
                        enabled = !isSaving && previewBitmap != null,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFA8C7FA),
                            contentColor = Color(0xFF062E6F)
                        )
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Save copy", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Live Edited Preview Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBitmap
                if (bmp == null) {
                    CircularProgressIndicator(color = Color.White)
                } else {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Edited preview",
                        contentScale = ContentScale.Fit,
                        colorFilter = composeColorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                rotationZ = rotationDeg,
                                scaleX = if (flipH) -1f else 1f
                            )
                    )
                }
            }

            // Controls Drawer
            Surface(
                color = Color(0xFF1B1C1E),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Tab Content
                    when (activeTab) {
                        EditorTab.FILTERS -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // One-tap Auto Enhance button
                                FilterChip(
                                    selected = preset == PhotoFilterPreset.VIVID && contrast > 1.05f,
                                    onClick = {
                                        preset = PhotoFilterPreset.VIVID
                                        brightness = 10f
                                        contrast = 1.14f
                                        saturation = 1.22f
                                        warmth = 6f
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("Enhance") },
                                    shape = CircleShape,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF004A77),
                                        selectedLabelColor = Color(0xFFC2E7FF),
                                        labelColor = Color.White
                                    )
                                )
                                PhotoFilterPreset.entries.forEach { p ->
                                    val isSel = preset == p
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isSel) Color(0xFF004A77) else Color(0xFF282A2C))
                                            .border(
                                                width = if (isSel) 1.5.dp else 0.dp,
                                                color = if (isSel) Color(0xFFA8C7FA) else Color.Transparent,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable { preset = p }
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = p.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isSel) Color(0xFFC2E7FF) else Color.White
                                        )
                                    }
                                }
                            }
                        }

                        EditorTab.ADJUST -> {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                EditorSliderRow("Brightness", brightness, -60f..60f) { brightness = it }
                                EditorSliderRow("Contrast", contrast, 0.6f..1.6f) { contrast = it }
                                EditorSliderRow("Saturation", saturation, 0f..2f) { saturation = it }
                                EditorSliderRow("Warmth", warmth, -40f..40f) { warmth = it }
                            }
                        }

                        EditorTab.CROP -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                TransformActionButton(
                                    icon = Icons.Rounded.RotateRight,
                                    label = "Rotate 90°",
                                    onClick = { rotationDeg = (rotationDeg + 90f) % 360f }
                                )
                                TransformActionButton(
                                    icon = Icons.Rounded.Flip,
                                    label = if (flipH) "Flipped" else "Flip Horizontal",
                                    onClick = { flipH = !flipH }
                                )
                            }
                        }
                    }

                    // Bottom Editor Mode Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        EditorTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            TextButton(onClick = { activeTab = tab }) {
                                Text(
                                    text = tab.label,
                                    color = if (selected) Color(0xFFA8C7FA) else Color.White.copy(alpha = 0.65f),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.width(82.dp)
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFFA8C7FA),
                activeTrackColor = Color(0xFFA8C7FA),
                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
            ),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TransformActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF282A2C)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = label, tint = Color(0xFFA8C7FA))
            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun buildEditColorMatrix(
    preset: PhotoFilterPreset,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float
): ColorMatrix {
    val cm = ColorMatrix()

    // Base saturation from slider + preset
    val satMult = when (preset) {
        PhotoFilterPreset.BW, PhotoFilterPreset.NOIR -> 0f
        PhotoFilterPreset.VIVID -> saturation * 1.32f
        PhotoFilterPreset.FADE -> saturation * 0.72f
        else -> saturation
    }
    val satMatrix = ColorMatrix().apply { setSaturation(satMult) }
    cm.postConcat(satMatrix)

    // Preset contrast / tint
    val presetContrast = when (preset) {
        PhotoFilterPreset.NOIR -> 1.32f
        PhotoFilterPreset.FADE -> 0.88f
        PhotoFilterPreset.VIVID -> 1.08f
        else -> 1f
    }
    val finalContrast = contrast * presetContrast
    val offset = (-0.5f * finalContrast + 0.5f) * 255f + brightness + if (preset == PhotoFilterPreset.FADE) 18f else 0f

    val rBoost = when (preset) {
        PhotoFilterPreset.WARM -> 20f
        PhotoFilterPreset.COOL -> -12f
        else -> 0f
    } + warmth * 0.7f

    val gBoost = when (preset) {
        PhotoFilterPreset.EMERALD -> 18f
        else -> 0f
    }

    val bBoost = when (preset) {
        PhotoFilterPreset.COOL -> 22f
        PhotoFilterPreset.WARM -> -16f
        else -> 0f
    } - warmth * 0.6f

    val adj = ColorMatrix(
        floatArrayOf(
            finalContrast, 0f, 0f, 0f, offset + rBoost,
            0f, finalContrast, 0f, 0f, offset + gBoost,
            0f, 0f, finalContrast, 0f, offset + bBoost,
            0f, 0f, 0f, 1f, 0f
        )
    )
    cm.postConcat(adj)
    return cm
}

private fun renderEditedJpeg(
    imageFile: File,
    preset: PhotoFilterPreset,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float,
    rotationDeg: Float,
    flipH: Boolean
): ByteArray? {
    return try {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imageFile.absolutePath, opts)
        var sample = 1
        while (opts.outWidth / sample > 2048 || opts.outHeight / sample > 2048) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            imageFile.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null

        val matrix = Matrix().apply {
            if (flipH) postScale(-1f, 1f, decoded.width / 2f, decoded.height / 2f)
            if (rotationDeg != 0f) postRotate(rotationDeg)
        }
        val transformed = if (!matrix.isIdentity) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                .also { if (it != decoded) decoded.recycle() }
        } else decoded

        val outBmp = Bitmap.createBitmap(transformed.width, transformed.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(
                buildEditColorMatrix(preset, brightness, contrast, saturation, warmth)
            )
        }
        canvas.drawBitmap(transformed, 0f, 0f, paint)
        transformed.recycle()

        ByteArrayOutputStream().use { baos ->
            outBmp.compress(Bitmap.CompressFormat.JPEG, 92, baos)
            outBmp.recycle()
            baos.toByteArray()
        }
    } catch (_: Exception) {
        null
    }
}
