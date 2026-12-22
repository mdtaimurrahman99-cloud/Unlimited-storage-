package com.example.data.local

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.ui.utils.FileCategory
import com.example.ui.utils.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class DeviceFileItem(
    val file: File,
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val mimeType: String,
    val category: FileCategory,
    val childCount: Int? = null
)

object DeviceStorageBrowser {

    fun rootDirectory(): File = Environment.getExternalStorageDirectory()

    fun hasAllFilesAccess(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            val readGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            readGranted
        }
    }

    fun buildAllFilesAccessIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appIntent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            if (appIntent.resolveActivity(context.packageManager) != null) {
                return appIntent
            }
            return Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        }
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    fun mimeTypeForFile(file: File): String {
        val ext = file.extension.lowercase(Locale.US)
        if (ext.isEmpty()) return "application/octet-stream"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: when (ext) {
                "apk" -> "application/vnd.android.package-archive"
                "mkv" -> "video/x-matroska"
                "flac" -> "audio/flac"
                "json" -> "application/json"
                "md" -> "text/markdown"
                else -> "application/octet-stream"
            }
    }

    suspend fun listDirectory(
        dir: File,
        showHidden: Boolean,
        sortBy: String,
        sortAsc: Boolean,
        showFoldersFirst: Boolean
    ): List<DeviceFileItem> = withContext(Dispatchers.IO) {
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return@withContext emptyList()
        val mapped = children
            .filter { file -> showHidden || !file.name.startsWith('.') }
            .map { file ->
                val isDir = file.isDirectory
                val mime = if (isDir) "resource/folder" else mimeTypeForFile(file)
                val category = if (isDir) FileCategory.OTHER else Formatters.classifyMime(mime, file.name)
                val size = if (isDir) 0L else runCatching { file.length() }.getOrDefault(0L)
                val modified = runCatching { file.lastModified() }.getOrDefault(0L)
                DeviceFileItem(
                    file = file,
                    name = file.name,
                    path = file.absolutePath,
                    isDirectory = isDir,
                    sizeBytes = size,
                    lastModifiedMs = modified,
                    mimeType = mime,
                    category = category
                )
            }
        sortDeviceItems(mapped, sortBy, sortAsc, showFoldersFirst)
    }

    fun sortDeviceItems(
        items: List<DeviceFileItem>,
        sortBy: String,
        sortAsc: Boolean,
        showFoldersFirst: Boolean
    ): List<DeviceFileItem> {
        val baseComparator: Comparator<DeviceFileItem> = when (sortBy.uppercase(Locale.US)) {
            "DATE" -> compareBy<DeviceFileItem> { it.lastModifiedMs }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            "SIZE" -> compareBy<DeviceFileItem> { it.sizeBytes }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            "TYPE" -> compareBy<DeviceFileItem> {
                if (it.isDirectory) "00_folder" else it.file.extension.lowercase(Locale.US)
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val directional = if (sortAsc) baseComparator else baseComparator.reversed()
        return if (showFoldersFirst) {
            items.sortedWith(
                compareBy<DeviceFileItem> { if (it.isDirectory) 0 else 1 }.then(directional)
            )
        } else {
            items.sortedWith(directional)
        }
    }

    fun breadcrumbsFor(currentDir: File, rootDir: File): List<File> {
        val rootCanonical = runCatching { rootDir.canonicalPath }.getOrDefault(rootDir.absolutePath)
        val trail = mutableListOf<File>()
        var cursor: File? = currentDir
        while (cursor != null) {
            trail.add(cursor)
            val cursorCanonical = runCatching { cursor.canonicalPath }.getOrDefault(cursor.absolutePath)
            if (cursorCanonical == rootCanonical) break
            cursor = cursor.parentFile
        }
        return trail.reversed()
    }

    fun fileProviderUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun openFileWithSystem(context: Context, item: DeviceFileItem): Result<Unit> {
        return runCatching {
            val uri = fileProviderUri(context, item.file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                val fallback = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(fallback, "Open with"))
            }
        }
    }

    fun shareFileWithSystem(context: Context, item: DeviceFileItem): Result<Unit> {
        return runCatching {
            val uri = fileProviderUri(context, item.file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${item.name}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun renameDeviceItem(item: DeviceFileItem, rawNewName: String): Result<File> {
        return runCatching {
            val trimmed = rawNewName.trim()
            require(trimmed.isNotEmpty()) { "Name cannot be empty" }
            require(!trimmed.contains('/')) { "Name cannot contain '/'" }
            val parent = item.file.parentFile ?: error("Missing parent directory")
            val target = File(parent, trimmed)
            if (target.exists() && target.absolutePath != item.file.absolutePath) {
                error("A file or folder named '$trimmed' already exists")
            }
            check(item.file.renameTo(target)) { "Could not rename '${item.name}'" }
            target
        }
    }

    fun deleteDeviceItem(item: DeviceFileItem): Result<Unit> {
        return runCatching {
            val ok = if (item.isDirectory) item.file.deleteRecursively() else item.file.delete()
            check(ok || !item.file.exists()) { "Could not delete '${item.name}'" }
        }
    }

    fun createFolder(parentDir: File, rawName: String): Result<File> {
        return runCatching {
            val trimmed = rawName.trim()
            require(trimmed.isNotEmpty()) { "Folder name cannot be empty" }
            require(!trimmed.contains('/')) { "Folder name cannot contain '/'" }
            val target = File(parentDir, trimmed)
            if (target.exists()) error("'$trimmed' already exists")
            check(target.mkdirs()) { "Could not create folder '$trimmed'" }
            target
        }
    }
}
