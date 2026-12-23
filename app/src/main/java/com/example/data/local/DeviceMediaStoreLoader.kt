package com.example.data.local

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.ui.utils.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class DeviceMediaPermissionState {
    GRANTED_FULL,
    GRANTED_LIMITED,
    DENIED
}

data class DeviceMediaItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateTakenMs: Long,
    val isVideo: Boolean,
    val durationMs: Long = 0L,
    val bucketName: String = "",
    val filePath: String = ""
)

data class DeviceCategoryCounts(
    val images: Int = 0,
    val videos: Int = 0,
    val audio: Int = 0,
    val docs: Int = 0,
    val apps: Int = 0,
    val archives: Int = 0
)

data class DeviceAudioItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val dateModifiedMs: Long
)

object DeviceMediaStoreLoader {

    fun requiredMediaPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    fun requiredAudioPermission(): String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    fun permissionState(context: Context): DeviceMediaPermissionState {
        // Full All Files Access covers MediaStore reads cleanly as well
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) {
            return DeviceMediaPermissionState.GRANTED_FULL
        }
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val img = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_IMAGES
                ) == PackageManager.PERMISSION_GRANTED
                val vid = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_VIDEO
                ) == PackageManager.PERMISSION_GRANTED
                if (img && vid) {
                    DeviceMediaPermissionState.GRANTED_FULL
                } else if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    DeviceMediaPermissionState.GRANTED_LIMITED
                } else if (img || vid) {
                    DeviceMediaPermissionState.GRANTED_LIMITED
                } else {
                    DeviceMediaPermissionState.DENIED
                }
            }
            else -> {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) DeviceMediaPermissionState.GRANTED_FULL else DeviceMediaPermissionState.DENIED
            }
        }
    }

    suspend fun loadDeviceMedia(
        context: Context,
        sortAsc: Boolean = false
    ): List<DeviceMediaItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<DeviceMediaItem>()
        val resolver = context.contentResolver
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} ${if (sortAsc) "ASC" else "DESC"}"

        // Query Images
        runCatching {
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.MIME_TYPE,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.DATE_TAKEN,
                MediaStore.Images.Media.DATE_MODIFIED,
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Images.Media.DATA
            )
            resolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.Images.Media.SIZE)
                val takenCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
                val modCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED)
                val bucketCol = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Images.Media.DATA)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else "IMG_$id.jpg"
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "image/jpeg" else "image/jpeg"
                    val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                    val taken = if (takenCol >= 0 && !cursor.isNull(takenCol)) cursor.getLong(takenCol) else 0L
                    val modifiedSec = if (modCol >= 0 && !cursor.isNull(modCol)) cursor.getLong(modCol) else 0L
                    val ts = if (taken > 0L) taken else modifiedSec * 1000L
                    val bucket = if (bucketCol >= 0) cursor.getString(bucketCol).orEmpty() else ""
                    val path = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""

                    result += DeviceMediaItem(
                        id = id,
                        uri = uri,
                        name = name.ifBlank { "IMG_$id.jpg" },
                        mimeType = mime,
                        sizeBytes = size,
                        dateTakenMs = ts,
                        isVideo = false,
                        bucketName = bucket,
                        filePath = path
                    )
                }
            }
        }

        // Query Videos
        runCatching {
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_TAKEN,
                MediaStore.Video.Media.DATE_MODIFIED,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Video.Media.DATA
            )
            resolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val takenCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_TAKEN)
                val modCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else "VID_$id.mp4"
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "video/mp4" else "video/mp4"
                    val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                    val taken = if (takenCol >= 0 && !cursor.isNull(takenCol)) cursor.getLong(takenCol) else 0L
                    val modifiedSec = if (modCol >= 0 && !cursor.isNull(modCol)) cursor.getLong(modCol) else 0L
                    val ts = if (taken > 0L) taken else modifiedSec * 1000L
                    val duration = if (durCol >= 0 && !cursor.isNull(durCol)) cursor.getLong(durCol) else 0L
                    val bucket = if (bucketCol >= 0) cursor.getString(bucketCol).orEmpty() else ""
                    val path = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""

                    result += DeviceMediaItem(
                        id = id,
                        uri = uri,
                        name = name.ifBlank { "VID_$id.mp4" },
                        mimeType = mime,
                        sizeBytes = size,
                        dateTakenMs = ts,
                        isVideo = true,
                        durationMs = duration,
                        bucketName = bucket,
                        filePath = path
                    )
                }
            }
        }

        if (sortAsc) result.sortedBy { it.dateTakenMs } else result.sortedByDescending { it.dateTakenMs }
    }

    fun hasAudioPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) {
            return true
        }
        return ContextCompat.checkSelfPermission(
            context,
            requiredAudioPermission()
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadDeviceAudio(
        context: Context,
        sortAsc: Boolean = false
    ): List<DeviceAudioItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<DeviceAudioItem>()
        val resolver = context.contentResolver
        val sortOrder = "${MediaStore.Audio.Media.DATE_MODIFIED} ${if (sortAsc) "ASC" else "DESC"}"
        runCatching {
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATE_MODIFIED
            )
            resolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.SIZE} > 10000",
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val dispCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val modCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
                    val rawDisp = if (dispCol >= 0) cursor.getString(dispCol).orEmpty() else ""
                    val title = rawTitle.ifBlank { rawDisp.ifBlank { "Track_$id" } }
                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty() else ""
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Unknown artist" else rawArtist
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "audio/mpeg" else "audio/mpeg"
                    val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                    val dur = if (durCol >= 0 && !cursor.isNull(durCol)) cursor.getLong(durCol) else 0L
                    val mod = if (modCol >= 0 && !cursor.isNull(modCol)) cursor.getLong(modCol) * 1000L else 0L
                    result += DeviceAudioItem(
                        id = id,
                        uri = uri,
                        title = title,
                        artist = artist,
                        mimeType = mime,
                        sizeBytes = size,
                        durationMs = dur,
                        dateModifiedMs = mod
                    )
                }
            }
        }
        result
    }

    suspend fun loadCategoryCounts(context: Context): DeviceCategoryCounts = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val images = queryCount(resolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        val videos = queryCount(resolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        val audio = queryCount(resolver, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI)

        var docs = 0
        var apps = 0
        var archives = 0

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) {
            val roots = listOf(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            ).filter { it.exists() && it.isDirectory }
            val docExts = setOf("pdf", "txt", "md", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "json", "xml")
            val archiveExts = setOf("zip", "rar", "7z", "tar", "gz")
            roots.forEach { dir ->
                runCatching {
                    dir.walkTopDown().maxDepth(3).forEach { file ->
                        if (file.isFile && !file.name.startsWith('.')) {
                            val ext = file.extension.lowercase(Locale.US)
                            when {
                                ext in docExts -> docs++
                                ext == "apk" -> apps++
                                ext in archiveExts -> archives++
                            }
                        }
                    }
                }
            }
        }

        DeviceCategoryCounts(
            images = images,
            videos = videos,
            audio = audio,
            docs = docs,
            apps = apps,
            archives = archives
        )
    }

    private fun queryCount(resolver: android.content.ContentResolver, uri: Uri): Int {
        return runCatching {
            resolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use { cursor ->
                cursor.count
            } ?: 0
        }.getOrDefault(0)
    }

    fun groupByTimeline(items: List<DeviceMediaItem>): Map<String, List<DeviceMediaItem>> {
        val grouped = linkedMapOf<String, MutableList<DeviceMediaItem>>()
        items.forEach { item ->
            val label = Formatters.timelineGroupLabel(
                if (item.dateTakenMs > 0L) item.dateTakenMs else System.currentTimeMillis()
            )
            grouped.getOrPut(label) { mutableListOf() }.add(item)
        }
        return grouped
    }

    fun formatDuration(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun shareMediaItem(context: Context, item: DeviceMediaItem): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, item.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share ${item.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun openMediaWithSystem(context: Context, item: DeviceMediaItem): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(item.uri, item.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun deleteMediaItem(context: Context, item: DeviceMediaItem): Result<Unit> = runCatching {
        if (item.filePath.isNotBlank()) {
            val file = File(item.filePath)
            if (file.exists() && file.delete()) {
                runCatching { context.contentResolver.delete(item.uri, null, null) }
                return@runCatching
            }
        }
        val rows = context.contentResolver.delete(item.uri, null, null)
        check(rows > 0) { "Could not delete '${item.name}'" }
    }
}
