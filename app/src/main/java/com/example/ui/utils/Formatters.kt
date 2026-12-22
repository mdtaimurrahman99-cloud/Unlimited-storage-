package com.example.ui.utils

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class FileCategory {
    IMAGE,
    VIDEO,
    AUDIO,
    PDF,
    TEXT,
    APP,
    ARCHIVE,
    OTHER
}

object Formatters {

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatSpeed(bytesPerSec: Double): String {
        if (bytesPerSec <= 0.0) return "0 KB/s"
        val kb = bytesPerSec / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.0f KB/s", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB/s", mb)
    }

    fun formatDateTime(millis: Long): String {
        val fmt = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        val fmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun timelineGroupLabel(millis: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = millis }

        val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
        val nowDay = now.get(Calendar.DAY_OF_YEAR)
        val targetDay = target.get(Calendar.DAY_OF_YEAR)

        if (sameYear && nowDay == targetDay) return "Today"
        if (sameYear && nowDay - targetDay == 1) return "Yesterday"
        if (sameYear && now.get(Calendar.MONTH) == target.get(Calendar.MONTH)) return "This Month"
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun classifyMime(mimeType: String, fileName: String): FileCategory {
        val lowerMime = mimeType.lowercase(Locale.US)
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)

        return when {
            lowerMime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic") ->
                FileCategory.IMAGE
            lowerMime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "webm", "avi", "3gp") ->
                FileCategory.VIDEO
            lowerMime.startsWith("audio/") || ext in setOf("mp3", "wav", "ogg", "m4a", "flac", "aac") ->
                FileCategory.AUDIO
            lowerMime == "application/pdf" || ext == "pdf" ->
                FileCategory.PDF
            lowerMime.startsWith("text/") ||
                lowerMime.contains("json") ||
                lowerMime.contains("xml") ||
                lowerMime.contains("javascript") ||
                ext in setOf(
                    "txt", "md", "json", "xml", "csv", "log", "kt", "java",
                    "ts", "tsx", "js", "py", "html", "css", "yaml", "yml", "sh", "sql"
                ) -> FileCategory.TEXT
            ext == "apk" || lowerMime == "application/vnd.android.package-archive" ->
                FileCategory.APP
            ext in setOf("zip", "rar", "7z", "tar", "gz") ||
                lowerMime.contains("zip") || lowerMime.contains("archive") ->
                FileCategory.ARCHIVE
            else -> FileCategory.OTHER
        }
    }

    fun formatDisplayFileName(name: String, showExtensions: Boolean): String {
        if (showExtensions) return name
        if (name.startsWith('.') && name.indexOf('.', 1) == -1) return name
        val dot = name.lastIndexOf('.')
        return if (dot > 0) name.substring(0, dot) else name
    }

    fun trashDaysRemaining(trashedTimestampMs: Long, retentionDays: Int = 30): Int {
        val elapsedMs = (System.currentTimeMillis() - trashedTimestampMs).coerceAtLeast(0L)
        val elapsedDays = (elapsedMs / (24L * 60L * 60L * 1000L)).toInt()
        return (retentionDays - elapsedDays).coerceIn(0, retentionDays)
    }

    fun queryUriMeta(context: Context, uri: Uri): Triple<String, Long, String> {
        if (uri.scheme == "file") {
            val filePath = uri.path
            if (!filePath.isNullOrBlank()) {
                val file = java.io.File(filePath)
                val name = file.name.ifBlank { "file_${System.currentTimeMillis()}" }
                val size = if (file.exists()) file.length() else -1L
                val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                val detectedMime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                    ?: "application/octet-stream"
                return Triple(name, size, detectedMime)
            }
        }
        var name = "file_${System.currentTimeMillis()}"
        var size = -1L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }
        val detectedMime = context.contentResolver.getType(uri)
            ?: MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase(Locale.US))
            ?: "application/octet-stream"
        return Triple(name, size, detectedMime)
    }
}
