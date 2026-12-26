package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.graphics.Rect
import android.graphics.RectF
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.R
import com.example.data.backup.BackupIndexImportResult
import com.example.data.backup.FolderWatcher
import com.example.data.backup.IndexBackupManager
import com.example.data.crypto.KeystoreSecretStore
import com.example.data.crypto.VaultCryptoManager
import com.example.data.local.ActivityLogEntity
import com.example.data.local.ChunkEntity
import com.example.data.local.FileEntity
import com.example.data.local.FolderEntity
import com.example.data.local.TelefyDao
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserSettings
import com.example.data.telegram.TelegramAccountAuthState
import com.example.data.telegram.TelegramAccountClient
import com.example.data.telegram.TelegramBotClient
import com.example.data.telegram.TelegramConnectionResult
import com.example.ui.utils.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.SecretKey

enum class TransferDirection { UPLOAD, DOWNLOAD }
enum class TransferStatus { QUEUED, RUNNING, COMPLETED, FAILED, CANCELLED }

data class TransferTask(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val direction: TransferDirection,
    val status: TransferStatus = TransferStatus.QUEUED,
    val totalBytes: Long = 0L,
    val processedBytes: Long = 0L,
    val currentChunk: Int = 0,
    val totalChunks: Int = 1,
    val speedBytesPerSec: Double = 0.0,
    val modeLabel: String = "Local Fallback",
    val detailMessage: String = "Preparing...",
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (totalBytes > 0) (processedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

class TelefyRepository(
    private val context: Context,
    private val dao: TelefyDao,
    private val prefs: AppPreferences,
    private val telegramClient: TelegramBotClient = TelegramBotClient(),
    val accountClient: TelegramAccountClient = TelegramAccountClient(context)
) {
    val foldersFlow: Flow<List<FolderEntity>> = dao.observeAllFolders()
    val filesFlow: Flow<List<FileEntity>> = dao.observeAllFiles()
    val chunksFlow: Flow<List<ChunkEntity>> = dao.observeAllChunks()
    val activityLogsFlow: Flow<List<ActivityLogEntity>> = dao.observeActivityLogs()
    val settingsFlow: Flow<UserSettings> = prefs.settingsFlow
    val accountAuthState: StateFlow<TelegramAccountAuthState> = accountClient.authState

    private val _transfers = MutableStateFlow<List<TransferTask>>(emptyList())
    val transfersFlow: StateFlow<List<TransferTask>> = _transfers.asStateFlow()

    private val cancelledTaskIds = mutableSetOf<String>()

    private val chunksRootDir: File
        get() = File(context.filesDir, "chunks").apply { mkdirs() }

    private val previewCacheDir: File
        get() = File(context.cacheDir, "previews").apply { mkdirs() }

    private val thumbsRootDir: File
        get() = File(context.filesDir, "thumbs").apply { mkdirs() }

    data class DuplicateUploadItem(
        val uri: Uri,
        val fileName: String,
        val sha256: String,
        val existingFileName: String
    )

    data class FreeSpaceSummary(
        val fileCount: Int,
        val reclaimableBytes: Long
    )

    private fun isOnMeteredNetwork(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun checkNetworkAllowance(settings: UserSettings, bytesToUpload: Long): String? {
        val metered = isOnMeteredNetwork()
        if (settings.wifiOnlyUpload && metered) {
            return "Wi-Fi only mode is ON. Connect to Wi-Fi to upload."
        }
        if (metered && settings.mobileDataLimitMb > 0) {
            val limitBytes = settings.mobileDataLimitMb.toLong() * 1024L * 1024L
            if (settings.dailyMobileBytesUsed + bytesToUpload > limitBytes) {
                return "Daily mobile data limit (${settings.mobileDataLimitMb} MB) reached."
            }
        }
        return null
    }

    private suspend fun recordUploadDataIfMetered(bytes: Long) {
        if (bytes > 0L && isOnMeteredNetwork()) {
            prefs.recordMobileDataBytesUsed(bytes)
        }
    }

    suspend fun migrateLegacySecrets() = withContext(Dispatchers.IO) {
        prefs.migrateLegacyPlaintextSecrets()
    }

    suspend fun ensureSeededWorkspace() = withContext(Dispatchers.IO) {
        prefs.migrateLegacyPlaintextSecrets()
        val settings = prefs.settingsFlow.first()
        var cameraFolderId: String? = null

        if (!settings.isSeeded) {
            val existingFolders = dao.getAllFoldersOnce()
            val existingFiles = dao.getAllFilesOnce()
            if (existingFolders.isEmpty() && existingFiles.isEmpty()) {
                val now = System.currentTimeMillis()
                val docsFolderId = UUID.randomUUID().toString()
                val mediaFolderId = UUID.randomUUID().toString()
                val wallpapersFolderId = UUID.randomUUID().toString()
                val archiveFolderId = UUID.randomUUID().toString()
                cameraFolderId = mediaFolderId

                dao.upsertFolders(
                    listOf(
                        FolderEntity(id = mediaFolderId, name = "Camera Backup", colorKey = "amber", isStarred = true, createdAt = now - 86_400_000L, updatedAt = now),
                        FolderEntity(id = wallpapersFolderId, name = "Wallpapers", colorKey = "cyan", createdAt = now - 64_800_000L, updatedAt = now),
                        FolderEntity(id = docsFolderId, name = "Notes & Scans", colorKey = "indigo", isStarred = true, createdAt = now - 43_200_000L, updatedAt = now),
                        FolderEntity(id = archiveFolderId, name = "Split Archives", colorKey = "emerald", createdAt = now - 21_600_000L, updatedAt = now)
                    )
                )

                val readmeContent = """
                    # Telefy Photos — Quick Start Guide
                    
                    Welcome to **Telefy Photos**, your Google Photos–style gallery, backup drive, and encrypted Locked Folder.
                    
                    ## Key Features
                    - **Photos Timeline & Memories**: Browse your photos & videos chronologically with auto-generated Memory stories.
                    - **Photo Editor**: Tap any photo -> **Edit** for filters, Enhance, Brightness, Contrast, Saturation, Warmth, Rotate & Flip.
                    - **Collections**: Favorites, Locked Folder (AES-256-GCM), Archive, Trash, Albums, and Collage Maker.
                    - **Search**: Filter instantly by Photos, Videos, Favorites, Documents, Split Files, or dates.
                    - **Telegram Sync & Chunking**: Connect Telegram Phone + OTP or Bot API in the Connection tab for 2GB+ split backup.
                """.trimIndent().toByteArray(Charsets.UTF_8)

                saveRawBytesAsFile(
                    name = "Welcome_to_Telefy.md",
                    mimeType = "text/markdown",
                    bytes = readmeContent,
                    folderId = docsFolderId,
                    chunkSizeBytes = 20L * 1024L * 1024L,
                    isStarred = true,
                    caption = "Quick guide to Telefy Photos & Telegram backup",
                    createdAt = now - 3_600_000L
                )

                val splitPayload = ByteArray(320 * 1024) { idx -> (idx % 251).toByte() }
                saveRawBytesAsFile(
                    name = "Sample_MultiPart_Backup.bin",
                    mimeType = "application/octet-stream",
                    bytes = splitPayload,
                    folderId = archiveFolderId,
                    chunkSizeBytes = 128L * 1024L,
                    isStarred = false,
                    createdAt = now - 900_000L
                )

                log(
                    action = "Workspace Initialized",
                    detail = "Ready in Local Storage mode with albums & starter sample files.",
                    level = "INFO"
                )
            }
            prefs.setSeeded(true)
        }

        if (!settings.samplePhotosSeededV2) {
            val allFolders = dao.getAllFoldersOnce()
            val targetAlbum = cameraFolderId
                ?: allFolders.firstOrNull { !it.isVault && !it.isTrashed && it.name.contains("Camera", ignoreCase = true) }?.id
                ?: allFolders.firstOrNull { !it.isVault && !it.isTrashed }?.id
            val wallpaperAlbum = allFolders.firstOrNull { !it.isVault && !it.isTrashed && it.name.contains("Wallpaper", ignoreCase = true) }?.id
                ?: targetAlbum

            val now = System.currentTimeMillis()
            val existingNames = dao.getAllFilesOnce().map { it.name }.toSet()

            val starterPhotos = listOf(
                Triple(R.drawable.img_memory_sunset, "Golden_Coast_Sunset.jpg", Triple(targetAlbum, true, "Golden hour walk by the ocean waves")),
                Triple(R.drawable.img_memory_nature, "Alpine_Lake_Sunrise.jpg", Triple(wallpaperAlbum, true, "Misty morning reflections at the emerald lake")),
                Triple(R.drawable.img_memory_city, "Rooftop_Twilight_Cafe.jpg", Triple(targetAlbum, false, "Evening lights with friends above the skyline"))
            )

            starterPhotos.forEachIndexed { idx, (resId, fileName, meta) ->
                if (fileName !in existingNames) {
                    val bytes = readDrawableBytes(resId)
                    if (bytes != null) {
                        saveRawBytesAsFile(
                            name = fileName,
                            mimeType = "image/jpeg",
                            bytes = bytes,
                            folderId = meta.first,
                            chunkSizeBytes = 20L * 1024L * 1024L,
                            isStarred = meta.second,
                            caption = meta.third,
                            createdAt = when (idx) {
                                0 -> now - 600_000L
                                1 -> now - 86_400_000L - 1_200_000L
                                else -> now - 3 * 86_400_000L
                            }
                        )
                    }
                }
            }
            prefs.setSamplePhotosSeededV2(true)
        }

        // Self-heal any starter or stale local chunk paths from older installs/updates
        healMissingLocalFiles()
    }

    private suspend fun healMissingLocalFiles() = withContext(Dispatchers.IO) {
        val starterResMap = mapOf(
            "Golden_Coast_Sunset.jpg" to R.drawable.img_memory_sunset,
            "Alpine_Lake_Sunrise.jpg" to R.drawable.img_memory_nature,
            "Rooftop_Twilight_Cafe.jpg" to R.drawable.img_memory_city
        )
        val allFiles = dao.getAllFilesOnce()
        for (file in allFiles) {
            val chunks = dao.getChunksForFile(file.id).sortedBy { it.chunkIndex }
            if (chunks.isEmpty()) {
                val resId = starterResMap[file.name]
                val diskPart = File(chunksRootDir, "${file.id}/part_000.bin")
                if (!diskPart.exists() && resId != null) {
                    val bytes = readDrawableBytes(resId)
                    if (bytes != null) {
                        diskPart.parentFile?.mkdirs()
                        diskPart.writeBytes(bytes)
                    }
                }
                if (diskPart.exists() && diskPart.length() > 0L) {
                    dao.upsertChunks(
                        listOf(
                            ChunkEntity(
                                id = UUID.randomUUID().toString(),
                                fileId = file.id,
                                chunkIndex = 0,
                                sizeBytes = diskPart.length(),
                                localPath = diskPart.absolutePath,
                                telegramFileId = file.telegramFileId,
                                telegramMessageId = file.telegramMessageId,
                                sha256 = computeFileSha256(diskPart),
                                isEncrypted = file.isEncrypted
                            )
                        )
                    )
                }
                continue
            }

            val repaired = mutableListOf<ChunkEntity>()
            var changed = false
            for (chunk in chunks) {
                val current = chunk.localPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
                if (current != null) {
                    repaired += chunk
                    continue
                }
                val fallback = findLocalChunkOnDisk(file.id, chunk.chunkIndex)
                if (fallback != null) {
                    repaired += chunk.copy(localPath = fallback.absolutePath)
                    changed = true
                } else if (chunks.size == 1 && starterResMap.containsKey(file.name)) {
                    val resId = starterResMap[file.name]!!
                    val bytes = readDrawableBytes(resId)
                    if (bytes != null) {
                        val dest = File(chunksRootDir, "${file.id}/part_000.bin").apply { parentFile?.mkdirs() }
                        dest.writeBytes(bytes)
                        repaired += chunk.copy(
                            localPath = dest.absolutePath,
                            sizeBytes = dest.length(),
                            sha256 = computeFileSha256(dest)
                        )
                        changed = true
                    } else {
                        repaired += chunk
                    }
                } else {
                    repaired += chunk
                }
            }
            if (changed) dao.upsertChunks(repaired)
        }
    }

    private fun findLocalChunkOnDisk(fileId: String, chunkIndex: Int): File? {
        val dir = File(chunksRootDir, fileId)
        val bin = File(dir, "part_%03d.bin".format(chunkIndex))
        if (bin.exists() && bin.length() > 0L) return bin
        val enc = File(dir, "part_%03d.enc".format(chunkIndex))
        if (enc.exists() && enc.length() > 0L) return enc
        if (dir.exists() && dir.isDirectory) {
            val prefix = "part_%03d".format(chunkIndex)
            return dir.listFiles()?.firstOrNull {
                it.isFile && it.length() > 0L && (it.name.startsWith(prefix) || (chunkIndex == 0 && !it.name.endsWith(".tmp")))
            }
        }
        return null
    }

    private fun moveFileSafely(src: File, dest: File): Boolean {
        dest.parentFile?.mkdirs()
        if (dest.exists()) dest.delete()
        if (src.renameTo(dest)) return true
        return try {
            src.copyTo(dest, overwrite = true)
            src.delete()
            dest.exists() && dest.length() > 0L
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun resolveOrRecoverChunkFile(
        file: FileEntity,
        chunk: ChunkEntity,
        settings: UserSettings
    ): File? {
        chunk.localPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }?.let { return it }

        findLocalChunkOnDisk(file.id, chunk.chunkIndex)?.let { found ->
            dao.upsertChunks(listOf(chunk.copy(localPath = found.absolutePath)))
            return found
        }

        // Recover starter sample images from bundled drawables if missing
        val starterRes = when (file.name) {
            "Golden_Coast_Sunset.jpg" -> R.drawable.img_memory_sunset
            "Alpine_Lake_Sunrise.jpg" -> R.drawable.img_memory_nature
            "Rooftop_Twilight_Cafe.jpg" -> R.drawable.img_memory_city
            else -> null
        }
        if (starterRes != null && chunk.chunkIndex == 0) {
            val bytes = readDrawableBytes(starterRes)
            if (bytes != null) {
                val dest = File(chunksRootDir, "${file.id}/part_000.bin").apply { parentFile?.mkdirs() }
                dest.writeBytes(bytes)
                dao.upsertChunks(listOf(chunk.copy(localPath = dest.absolutePath, sizeBytes = dest.length())))
                return dest
            }
        }

        // Recover from Telegram Cloud (Bot API or Saved Messages) when remote ID exists
        val tgId = chunk.telegramFileId ?: if (file.chunkCount <= 1) file.telegramFileId else null
        val savedRemoteId = chunk.savedRemoteFileId ?: if (file.chunkCount <= 1) file.savedRemoteFileId else null
        val savedTdId = chunk.savedTdFileId ?: if (file.chunkCount <= 1) file.savedTdFileId else null

        val restoredDir = File(chunksRootDir, file.id).apply { mkdirs() }
        val ext = if (chunk.isEncrypted) "enc" else "bin"
        val restoredFile = File(restoredDir, "part_%03d.$ext".format(chunk.chunkIndex))

        if (!tgId.isNullOrBlank() && settings.isBotApiConfigured) {
            val ok = telegramClient.downloadFile(
                botToken = settings.telegramBotToken,
                telegramFileId = tgId,
                destination = restoredFile,
                baseUrl = settings.customBotApiUrl.ifBlank { null }
            )
            if (ok && restoredFile.exists() && restoredFile.length() > 0L) {
                dao.upsertChunks(listOf(chunk.copy(localPath = restoredFile.absolutePath)))
                return restoredFile
            }
        }

        if ((!savedRemoteId.isNullOrBlank() || (savedTdId ?: 0) > 0) && accountClient.isReady) {
            val ok = accountClient.downloadSavedMessageFile(
                remoteFileId = savedRemoteId,
                tdFileId = savedTdId,
                destination = restoredFile
            )
            if (ok && restoredFile.exists() && restoredFile.length() > 0L) {
                dao.upsertChunks(listOf(chunk.copy(localPath = restoredFile.absolutePath)))
                return restoredFile
            }
        }
        return null
    }

    suspend fun ensureThumbnailCached(file: FileEntity): File? = withContext(Dispatchers.IO) {
        file.thumbnailLocalPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }?.let { return@withContext it }
        val tgThumbId = file.thumbnailTelegramFileId
        if (!tgThumbId.isNullOrBlank()) {
            val settings = prefs.settingsFlow.first()
            if (settings.isBotApiConfigured) {
                val dest = File(thumbsRootDir, "${file.id}_thumb.jpg")
                val ok = telegramClient.downloadFile(
                    botToken = settings.telegramBotToken,
                    telegramFileId = tgThumbId,
                    destination = dest,
                    baseUrl = settings.customBotApiUrl.ifBlank { null }
                )
                if (ok && dest.exists() && dest.length() > 0L) {
                    dao.upsertFile(file.copy(thumbnailLocalPath = dest.absolutePath))
                    return@withContext dest
                }
            }
        }
        null
    }

    suspend fun findDuplicateUris(uris: List<Uri>): List<DuplicateUploadItem> = withContext(Dispatchers.IO) {
        val dupes = mutableListOf<DuplicateUploadItem>()
        for (uri in uris) {
            val (name, _, _) = Formatters.queryUriMeta(context, uri)
            val sha = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val digest = MessageDigest.getInstance("SHA-256")
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        digest.update(buf, 0, n)
                    }
                    digest.digest().joinToString("") { "%02x".format(it) }
                }.orEmpty()
            } catch (_: Exception) {
                ""
            }
            if (sha.isNotBlank()) {
                val existing = dao.getFileBySha256(sha)
                if (existing != null) {
                    dupes += DuplicateUploadItem(
                        uri = uri,
                        fileName = name,
                        sha256 = sha,
                        existingFileName = existing.name
                    )
                }
            }
        }
        dupes
    }

    private fun readDrawableBytes(resId: Int): ByteArray? {
        return try {
            context.resources.openRawResource(resId).use { it.readBytes() }
        } catch (_: Exception) {
            null
        }
    }

    private fun createStarterImageBytes(): ByteArray {
        val bmp = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, 960f, 540f,
            intArrayOf(Color.parseColor("#090D16"), Color.parseColor("#0D3A58"), Color.parseColor("#252D6B")),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, 960f, 540f, paint)
        paint.shader = null
        paint.color = Color.parseColor("#38BDF8")
        paint.alpha = 55
        canvas.drawCircle(760f, 140f, 180f, paint)
        paint.color = Color.parseColor("#818CF8")
        paint.alpha = 45
        canvas.drawCircle(200f, 410f, 150f, paint)
        paint.alpha = 240
        paint.color = Color.WHITE
        paint.textSize = 48f
        paint.isFakeBoldText = true
        canvas.drawText("Telefy Cloud Backup", 72f, 250f, paint)
        paint.textSize = 26f
        paint.isFakeBoldText = false
        paint.color = Color.parseColor("#BAE6FD")
        canvas.drawText("AES-256 Vault • Chunked Storage • Telegram Sync", 72f, 305f, paint)
        return ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            bmp.recycle()
            out.toByteArray()
        }
    }

    private suspend fun saveRawBytesAsFile(
        name: String,
        mimeType: String,
        bytes: ByteArray,
        folderId: String?,
        chunkSizeBytes: Long,
        isStarred: Boolean = false,
        caption: String = "",
        createdAt: Long = System.currentTimeMillis()
    ): FileEntity {
        val fileId = UUID.randomUUID().toString()
        val fileDir = File(chunksRootDir, fileId).apply { mkdirs() }
        val totalSize = bytes.size.toLong()
        val chunks = mutableListOf<ChunkEntity>()
        var offset = 0
        var index = 0
        while (offset < bytes.size || (bytes.isEmpty() && index == 0)) {
            val end = minOf(bytes.size, offset + chunkSizeBytes.toInt())
            val slice = bytes.copyOfRange(offset, end)
            val partFile = File(fileDir, "part_%03d.bin".format(index))
            partFile.writeBytes(slice)
            chunks += ChunkEntity(
                id = UUID.randomUUID().toString(),
                fileId = fileId,
                chunkIndex = index,
                sizeBytes = slice.size.toLong(),
                localPath = partFile.absolutePath,
                sha256 = VaultCryptoManager.sha256Hex(slice),
                isEncrypted = false
            )
            offset = end
            index++
            if (bytes.isEmpty()) break
        }
        val fileEntity = FileEntity(
            id = fileId,
            name = name,
            mimeType = mimeType,
            sizeBytes = totalSize,
            folderId = folderId,
            isStarred = isStarred,
            isSplit = chunks.size > 1,
            chunkCount = chunks.size,
            chunkSizeBytes = chunkSizeBytes,
            storageMode = "LOCAL_FALLBACK",
            sha256 = VaultCryptoManager.sha256Hex(bytes),
            caption = caption,
            createdAt = createdAt,
            updatedAt = createdAt
        )
        dao.upsertFile(fileEntity)
        dao.upsertChunks(chunks)
        return fileEntity
    }

    suspend fun uploadUris(
        uris: List<Uri>,
        targetFolderId: String?,
        isVault: Boolean,
        vaultKey: SecretKey?,
        chunkSizeMbOverride: Int? = null
    ) = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val requestedChunkMb = chunkSizeMbOverride ?: settings.chunkSizeMb
        val rawChunkBytes = requestedChunkMb.toLong().coerceAtLeast(1L) * 1024L * 1024L
        // Enforce 19 MB max chunk size whenever Bot API upload is active;
        // Saved Messages (MTProto / TDLib) supports up to 2 GB natively without splitting.
        val customBaseUrl = settings.customBotApiUrl.ifBlank { null }
        val boundedChunkBytes = when {
            settings.usesBotApiUpload -> TelegramBotClient.clampChunkBytes(rawChunkBytes, customBaseUrl)
            settings.usesSavedMessagesUpload -> 1900L * 1024L * 1024L
            else -> rawChunkBytes
        }
        val shouldEncryptAll = isVault || settings.encryptAllFiles
        val effectiveChunkBytes = boundedChunkBytes

        for (uri in uris) {
            val (name, reportedSize, mimeType) = Formatters.queryUriMeta(context, uri)
            val taskId = UUID.randomUUID().toString()
            val cloudLabel = settings.activeCloudSummary
            val modeLabel = when {
                isVault && settings.isTelegramConfigured -> "AES-256 + $cloudLabel"
                isVault -> "AES-256 Vault"
                shouldEncryptAll && settings.isTelegramConfigured -> "Encrypted + $cloudLabel"
                shouldEncryptAll -> "Encrypted Local"
                settings.isTelegramConfigured -> cloudLabel
                else -> "Local Storage"
            }
            val initialTotal = if (reportedSize > 0) reportedSize else 1L
            val estChunks = if (reportedSize > 0) ((reportedSize + effectiveChunkBytes - 1) / effectiveChunkBytes).toInt().coerceAtLeast(1) else 1

            addOrUpdateTask(
                TransferTask(
                    id = taskId,
                    fileName = name,
                    direction = TransferDirection.UPLOAD,
                    status = TransferStatus.RUNNING,
                    totalBytes = initialTotal,
                    processedBytes = 0L,
                    currentChunk = 1,
                    totalChunks = estChunks,
                    modeLabel = modeLabel,
                    detailMessage = "Uploading original quality (${Formatters.formatBytes(initialTotal)})..."
                )
            )

            try {
                // Always upload every image/video/file in its EXACT ORIGINAL size & bytes
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    processStreamUpload(
                        taskId = taskId,
                        inputStream = inputStream,
                        fileName = name,
                        mimeType = mimeType,
                        reportedSize = reportedSize,
                        targetFolderId = targetFolderId,
                        effectiveChunkBytes = effectiveChunkBytes,
                        isVault = isVault,
                        vaultKey = vaultKey,
                        settings = settings,
                        modeLabel = modeLabel
                    )
                } ?: throw IllegalStateException("Unable to read selected file.")
            } catch (e: Exception) {
                val cancelled = cancelledTaskIds.remove(taskId)
                updateTask(taskId) {
                    it.copy(
                        status = if (cancelled) TransferStatus.CANCELLED else TransferStatus.FAILED,
                        detailMessage = if (cancelled) "Cancelled" else "Failed",
                        errorMessage = e.localizedMessage
                    )
                }
                log(
                    action = if (cancelled) "Upload Cancelled" else "Upload Failed",
                    detail = "$name: ${e.localizedMessage ?: "Unknown error"}",
                    level = if (cancelled) "WARN" else "ERROR"
                )
            }
        }
    }

    suspend fun createTextFile(
        fileName: String,
        content: String,
        targetFolderId: String?,
        isVault: Boolean,
        vaultKey: SecretKey?
    ) = withContext(Dispatchers.IO) {
        val cleanName = if (fileName.contains('.')) fileName.trim() else "${fileName.trim()}.md"
        val bytes = content.toByteArray(Charsets.UTF_8)
        val settings = prefs.settingsFlow.first()
        val chunkBytes = settings.chunkSizeMb.toLong().coerceAtLeast(1L) * 1024L * 1024L
        val taskId = UUID.randomUUID().toString()
        val modeLabel = if (isVault) "AES-256 Vault" else if (settings.isTelegramConfigured) "Telegram Cloud" else "Local Fallback"

        addOrUpdateTask(
            TransferTask(
                id = taskId,
                fileName = cleanName,
                direction = TransferDirection.UPLOAD,
                status = TransferStatus.RUNNING,
                totalBytes = bytes.size.toLong().coerceAtLeast(1L),
                currentChunk = 1,
                totalChunks = 1,
                modeLabel = modeLabel,
                detailMessage = "Saving document..."
            )
        )

        try {
            bytes.inputStream().use { stream ->
                processStreamUpload(
                    taskId = taskId,
                    inputStream = stream,
                    fileName = cleanName,
                    mimeType = if (cleanName.endsWith(".json")) "application/json" else "text/markdown",
                    reportedSize = bytes.size.toLong(),
                    targetFolderId = targetFolderId,
                    effectiveChunkBytes = chunkBytes,
                    isVault = isVault,
                    vaultKey = vaultKey,
                    settings = settings,
                    modeLabel = modeLabel
                )
            }
        } catch (e: Exception) {
            updateTask(taskId) {
                it.copy(status = TransferStatus.FAILED, errorMessage = e.localizedMessage, detailMessage = "Failed")
            }
        }
    }

    private suspend fun processStreamUpload(
        taskId: String,
        inputStream: InputStream,
        fileName: String,
        mimeType: String,
        reportedSize: Long,
        targetFolderId: String?,
        effectiveChunkBytes: Long,
        isVault: Boolean,
        vaultKey: SecretKey?,
        settings: UserSettings,
        modeLabel: String
    ) {
        val shouldEncrypt = isVault || settings.encryptAllFiles
        val activeEncKey: SecretKey? = when {
            isVault -> vaultKey ?: throw IllegalStateException("Vault is locked. Unlock Vault before uploading encrypted files.")
            settings.encryptAllFiles -> KeystoreSecretStore.getFilesMasterKey()
            else -> null
        }

        val fileId = UUID.randomUUID().toString()
        val fileDir = File(chunksRootDir, fileId).apply { mkdirs() }
        val fullFileDigest = MessageDigest.getInstance("SHA-256")
        val chunkEntities = mutableListOf<ChunkEntity>()
        val customBaseUrl = settings.customBotApiUrl.ifBlank { null }
        val isImage = mimeType.startsWith("image/", ignoreCase = true)
        val isVideo = mimeType.startsWith("video/", ignoreCase = true)

        val copyBuf = ByteArray(256 * 1024)
        var chunkIndex = 0
        var totalBytesRead = 0L
        val startTimeNs = System.nanoTime()
        var lastUiEmitMs = 0L
        var reachedEof = false

        var firstTelegramFileId: String? = null
        var firstTelegramMsgId: Long? = null
        var firstSavedMsgId: Long? = null
        var firstSavedRemoteId: String? = null
        var firstSavedTdId: Int? = null
        var thumbLocalPath: String? = null
        var thumbTgFileId: String? = null
        var videoWidth = 0
        var videoHeight = 0
        var videoDurationSec = 0
        val wantBot = settings.usesBotApiUpload
        val wantSaved = settings.usesSavedMessagesUpload && accountClient.isReady
        var allChunksSyncedBot = wantBot
        var allChunksSyncedSaved = wantSaved

        while (!reachedEof) {
            if (cancelledTaskIds.contains(taskId)) {
                fileDir.deleteRecursively()
                throw IllegalStateException("Transfer cancelled by user")
            }

            val rawTempFile = File(fileDir, "raw_part_%03d.tmp".format(chunkIndex))
            var chunkPlainBytes = 0L
            val chunkDigest = MessageDigest.getInstance("SHA-256")

            FileOutputStream(rawTempFile).use { out ->
                while (chunkPlainBytes < effectiveChunkBytes) {
                    val toRead = minOf(copyBuf.size.toLong(), effectiveChunkBytes - chunkPlainBytes).toInt()
                    val n = inputStream.read(copyBuf, 0, toRead)
                    if (n < 0) {
                        reachedEof = true
                        break
                    }
                    if (n > 0) {
                        out.write(copyBuf, 0, n)
                        chunkDigest.update(copyBuf, 0, n)
                        fullFileDigest.update(copyBuf, 0, n)
                        chunkPlainBytes += n
                        totalBytesRead += n

                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastUiEmitMs >= 150L || reachedEof || chunkPlainBytes >= effectiveChunkBytes) {
                            lastUiEmitMs = nowMs
                            val elapsedSec = ((System.nanoTime() - startTimeNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                            val speed = totalBytesRead / elapsedSec
                            val estTotal = if (reportedSize > 0) maxOf(reportedSize, totalBytesRead) else totalBytesRead
                            val estChunks = ((estTotal + effectiveChunkBytes - 1) / effectiveChunkBytes).toInt().coerceAtLeast(chunkIndex + 1)

                            updateTask(taskId) {
                                it.copy(
                                    totalBytes = estTotal.coerceAtLeast(1L),
                                    processedBytes = totalBytesRead,
                                    currentChunk = chunkIndex + 1,
                                    totalChunks = estChunks,
                                    speedBytesPerSec = speed,
                                    detailMessage = "Chunk ${chunkIndex + 1}/$estChunks • ${if (shouldEncrypt) "Encrypting" else "Preparing"}..."
                                )
                            }
                        }
                    }
                }
            }

            if (chunkPlainBytes == 0L && chunkIndex > 0) {
                rawTempFile.delete()
                break
            }

            // Generate a small thumbnail BEFORE encrypting chunk 0 of an image or video (original bytes untouched!)
            if (chunkIndex == 0 && (isImage || isVideo) && !isVault) {
                val thumbDest = File(thumbsRootDir, "${fileId}_thumb.jpg")
                val generatedThumb = if (isImage) {
                    TelegramBotClient.generateThumbnailFile(rawTempFile, thumbDest)
                } else {
                    TelegramBotClient.extractVideoMetadata(rawTempFile)?.let { (w, h, dur) ->
                        videoWidth = w
                        videoHeight = h
                        videoDurationSec = dur
                    }
                    TelegramBotClient.generateVideoThumbnailFile(rawTempFile, thumbDest)
                }
                generatedThumb?.let { thumb ->
                    thumbLocalPath = thumb.absolutePath
                }
            }

            val finalChunkFile: File
            var ivBase64: String? = null
            if (shouldEncrypt && activeEncKey != null) {
                finalChunkFile = File(fileDir, "part_%03d.enc".format(chunkIndex))
                val encRes = VaultCryptoManager.encryptFileToChunk(rawTempFile, finalChunkFile, activeEncKey)
                rawTempFile.delete()
                ivBase64 = encRes.ivBase64
            } else {
                finalChunkFile = File(fileDir, "part_%03d.bin".format(chunkIndex))
                if (!moveFileSafely(rawTempFile, finalChunkFile)) {
                    throw IllegalStateException("Failed to save file chunk ${chunkIndex + 1} on device.")
                }
            }

            val chunkId = UUID.randomUUID().toString()
            val chunkSha = chunkDigest.digest().joinToString("") { "%02x".format(it) }
            val pendingChunk = ChunkEntity(
                id = chunkId,
                fileId = fileId,
                chunkIndex = chunkIndex,
                sizeBytes = finalChunkFile.length(),
                localPath = finalChunkFile.absolutePath,
                sha256 = chunkSha,
                isEncrypted = shouldEncrypt,
                ivBase64 = ivBase64,
                uploadStatus = "PENDING",
                retryCount = 0,
                lastError = null
            )

            // Persist chunk row early so crashes/kills can resume cleanly from Room
            var tgFileId: String? = null
            var tgMsgId: Long? = null
            var savedMsgId: Long? = null
            var savedRemoteId: String? = null
            var savedTdId: Int? = null
            var chunkStatus = "PENDING"
            var chunkRetries = 0
            var chunkLastError: String? = null

            if (wantBot || wantSaved) {
                val networkBlocked = checkNetworkAllowance(settings, finalChunkFile.length())
                if (networkBlocked != null) {
                    if (wantBot) allChunksSyncedBot = false
                    if (wantSaved) allChunksSyncedSaved = false
                    chunkStatus = "PENDING"
                    chunkLastError = networkBlocked
                } else {
                    val estTotalForUpload = if (reachedEof) totalBytesRead else maxOf(reportedSize, totalBytesRead)
                    val estChunks = ((estTotalForUpload + effectiveChunkBytes - 1) / effectiveChunkBytes)
                        .toInt().coerceAtLeast(chunkIndex + 1)
                    val isSingleChunkVideo = isVideo && !shouldEncrypt && chunkIndex == 0 && reachedEof && estChunks == 1
                    val uploadName = if (estChunks > 1) "${fileName}.part%03d".format(chunkIndex) else fileName
                    val captionText = "Telefy • ${if (isVault) "Encrypted Vault" else fileName}${if (estChunks > 1) " (${chunkIndex + 1})" else ""}"

                    var anyChunkUploaded = false
                    var anyChunkFailed = false

                    if (wantBot) {
                        val chunkStartOffset = (totalBytesRead - chunkPlainBytes).coerceAtLeast(0L)
                        val chunkUploadStartNs = System.nanoTime()
                        var lastHttpEmitMs = 0L
                        val onChunkUploadProgress: (Long, Long) -> Unit = { written, total ->
                            val nowMs = System.currentTimeMillis()
                            if (nowMs - lastHttpEmitMs >= 150L || written >= total) {
                                lastHttpEmitMs = nowMs
                                val safeTotal = total.coerceAtLeast(1L)
                                val elapsedSec = ((System.nanoTime() - chunkUploadStartNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                                val uploadSpeed = written / elapsedSec
                                val overallProcessed = (chunkStartOffset + written).coerceAtMost(estTotalForUpload.coerceAtLeast(1L))
                                val pct = ((written * 100L) / safeTotal).coerceIn(0L, 100L)
                                updateTask(taskId) {
                                    it.copy(
                                        totalBytes = estTotalForUpload.coerceAtLeast(1L),
                                        processedBytes = overallProcessed,
                                        currentChunk = chunkIndex + 1,
                                        totalChunks = estChunks,
                                        speedBytesPerSec = uploadSpeed,
                                        detailMessage = "Uploading ${if (isSingleChunkVideo) "video" else "part ${chunkIndex + 1}/$estChunks"} • $pct%"
                                    )
                                }
                            }
                        }

                        updateTask(taskId) {
                            it.copy(
                                currentChunk = chunkIndex + 1,
                                totalChunks = estChunks,
                                detailMessage = "Uploading ${if (isSingleChunkVideo) "video" else "chunk ${chunkIndex + 1}/$estChunks"}..."
                            )
                        }

                        val res = if (isSingleChunkVideo) {
                            telegramClient.sendVideoWithFallback(
                                botToken = settings.telegramBotToken,
                                chatId = settings.telegramChatId,
                                file = finalChunkFile,
                                uploadFileName = uploadName,
                                mimeType = mimeType.ifBlank { "video/mp4" },
                                caption = captionText,
                                thumbnailFile = thumbLocalPath?.let(::File),
                                width = videoWidth,
                                height = videoHeight,
                                durationSeconds = videoDurationSec,
                                baseUrl = customBaseUrl,
                                onAttemptFailed = { attempt, err, waitSec ->
                                    chunkRetries = attempt
                                    chunkLastError = if (waitSec > 0) "$err (retry in ${waitSec}s)" else err
                                    updateTask(taskId) {
                                        it.copy(detailMessage = if (waitSec > 0) "Bot retry #$attempt (${waitSec}s wait)..." else "Switching to document upload...")
                                    }
                                },
                                onProgress = onChunkUploadProgress
                            )
                        } else {
                            telegramClient.sendDocumentWithRetry(
                                botToken = settings.telegramBotToken,
                                chatId = settings.telegramChatId,
                                file = finalChunkFile,
                                uploadFileName = if (shouldEncrypt) "enc_${fileId.take(6)}_p$chunkIndex.enc" else uploadName,
                                caption = captionText,
                                baseUrl = customBaseUrl,
                                maxAttempts = 4,
                                onAttemptFailed = { attempt, err, waitSec ->
                                    chunkRetries = attempt
                                    chunkLastError = if (waitSec > 0) "$err (retry in ${waitSec}s)" else err
                                    updateTask(taskId) {
                                        it.copy(detailMessage = "Bot retry #$attempt (${waitSec}s wait)...")
                                    }
                                },
                                onProgress = onChunkUploadProgress
                            )
                        }
                        if (res.ok && res.fileId != null) {
                            tgFileId = res.fileId
                            tgMsgId = res.messageId
                            anyChunkUploaded = true
                            recordUploadDataIfMetered(finalChunkFile.length())
                            if (firstTelegramFileId == null) {
                                firstTelegramFileId = res.fileId
                                firstTelegramMsgId = res.messageId
                            }
                        } else {
                            allChunksSyncedBot = false
                            anyChunkFailed = true
                            chunkLastError = res.error ?: "Bot API error"
                            log(
                                action = "Bot Channel Fallback",
                                detail = "Chunk ${chunkIndex + 1} of $fileName queued locally (${res.error ?: "API error"}).",
                                level = "WARN",
                                fileId = fileId
                            )
                        }
                    }

                    if (wantSaved) {
                        updateTask(taskId) {
                            it.copy(
                                currentChunk = chunkIndex + 1,
                                totalChunks = estChunks,
                                detailMessage = "Uploading to Saved Messages..."
                            )
                        }
                        var lastSavedEmitMs = 0L
                        val savedRes = accountClient.uploadFileToSavedMessages(
                            file = finalChunkFile,
                            fileName = if (shouldEncrypt) "enc_${fileId.take(6)}_p$chunkIndex.enc" else uploadName,
                            mimeType = if (shouldEncrypt) "application/octet-stream" else mimeType,
                            caption = captionText,
                            isEncrypted = shouldEncrypt,
                            onProgress = { written, total ->
                                val nowMs = System.currentTimeMillis()
                                if (nowMs - lastSavedEmitMs >= 150L || written >= total) {
                                    lastSavedEmitMs = nowMs
                                    updateTask(taskId) {
                                        it.copy(
                                            processedBytes = written.coerceAtMost(total.coerceAtLeast(1L)),
                                            totalBytes = total.coerceAtLeast(it.totalBytes),
                                            detailMessage = "Saved Messages • ${Formatters.formatBytes(written)} / ${Formatters.formatBytes(total)}"
                                        )
                                    }
                                }
                            }
                        )
                        if (savedRes.ok && savedRes.messageId != null) {
                            savedMsgId = savedRes.messageId
                            savedRemoteId = savedRes.remoteFileId
                            savedTdId = savedRes.tdFileId
                            anyChunkUploaded = true
                            recordUploadDataIfMetered(finalChunkFile.length())
                            if (firstSavedMsgId == null) {
                                firstSavedMsgId = savedRes.messageId
                                firstSavedRemoteId = savedRes.remoteFileId
                                firstSavedTdId = savedRes.tdFileId
                            }
                        } else {
                            allChunksSyncedSaved = false
                            anyChunkFailed = true
                            chunkLastError = savedRes.error ?: "Saved Messages upload error"
                            log(
                                action = "Saved Messages Fallback",
                                detail = "Part ${chunkIndex + 1} of $fileName failed (${savedRes.error ?: "TDLib error"}).",
                                level = "WARN",
                                fileId = fileId
                            )
                        }
                    }

                    chunkStatus = when {
                        anyChunkUploaded && !anyChunkFailed -> "COMPLETED"
                        anyChunkUploaded && anyChunkFailed -> "COMPLETED"
                        else -> "FAILED"
                    }
                }
            }

            chunkEntities += pendingChunk.copy(
                telegramFileId = tgFileId,
                telegramMessageId = tgMsgId,
                savedMessageId = savedMsgId,
                savedRemoteFileId = savedRemoteId,
                savedTdFileId = savedTdId,
                uploadStatus = chunkStatus,
                retryCount = chunkRetries,
                lastError = chunkLastError
            )
            chunkIndex++
            if (chunkPlainBytes == 0L) break
        }

        // Upload small thumbnail separately when Bot API channel is active so restore previews show immediately
        if (thumbLocalPath != null && wantBot && checkNetworkAllowance(settings, 128_000L) == null) {
            val thumbFile = File(thumbLocalPath)
            if (thumbFile.exists() && thumbFile.length() > 0L) {
                val thumbRes = telegramClient.sendDocumentWithRetry(
                    botToken = settings.telegramBotToken,
                    chatId = settings.telegramChatId,
                    file = thumbFile,
                    uploadFileName = "thumb_${fileId.take(8)}.jpg",
                    caption = "Telefy Thumbnail • $fileName",
                    baseUrl = customBaseUrl,
                    maxAttempts = 2
                )
                if (thumbRes.ok && !thumbRes.fileId.isNullOrBlank()) {
                    thumbTgFileId = thumbRes.fileId
                    recordUploadDataIfMetered(thumbFile.length())
                }
            }
        }

        val now = System.currentTimeMillis()
        var displayName = fileName
        var storedMime = mimeType
        var encryptedMeta: String? = null
        var encryptedMetaIv: String? = null

        if (isVault && vaultKey != null) {
            val metaJson = JSONObject().apply {
                put("name", fileName)
                put("mimeType", mimeType)
            }.toString()
            val (cipherMeta, metaIv) = VaultCryptoManager.encryptString(metaJson, vaultKey)
            encryptedMeta = cipherMeta
            encryptedMetaIv = metaIv
            displayName = "vault_${fileId.take(8)}.enc"
            storedMime = "application/octet-stream"
        }

        val botOk = allChunksSyncedBot && firstTelegramFileId != null
        val savedOk = allChunksSyncedSaved && firstSavedMsgId != null
        val storageMode = when {
            isVault -> "ENCRYPTED_VAULT"
            botOk && savedOk -> "TELEGRAM_BOTH"
            savedOk -> "TELEGRAM_SAVED_MESSAGES"
            botOk -> "TELEGRAM_SYNCED"
            else -> "LOCAL_FALLBACK"
        }
        val verifiedCloud = (botOk || !wantBot) && (savedOk || !wantSaved) && (botOk || savedOk)

        val entity = FileEntity(
            id = fileId,
            name = displayName,
            mimeType = storedMime,
            sizeBytes = totalBytesRead,
            folderId = targetFolderId,
            isVault = isVault,
            isEncrypted = shouldEncrypt,
            encryptedMeta = encryptedMeta,
            encryptedMetaIv = encryptedMetaIv,
            isSplit = chunkEntities.size > 1,
            chunkCount = chunkEntities.size,
            chunkSizeBytes = effectiveChunkBytes,
            telegramFileId = firstTelegramFileId,
            telegramMessageId = firstTelegramMsgId,
            savedMessageId = firstSavedMsgId,
            savedRemoteFileId = firstSavedRemoteId,
            savedTdFileId = firstSavedTdId,
            storageMode = storageMode,
            sha256 = fullFileDigest.digest().joinToString("") { "%02x".format(it) },
            thumbnailTelegramFileId = thumbTgFileId,
            thumbnailLocalPath = thumbLocalPath,
            isVerified = verifiedCloud,
            createdAt = now,
            updatedAt = now
        )

        dao.upsertFile(entity)
        dao.upsertChunks(chunkEntities)

        updateTask(taskId) {
            it.copy(
                status = TransferStatus.COMPLETED,
                totalBytes = totalBytesRead.coerceAtLeast(1L),
                processedBytes = totalBytesRead.coerceAtLeast(1L),
                currentChunk = chunkEntities.size,
                totalChunks = chunkEntities.size,
                modeLabel = modeLabel,
                detailMessage = "Done • ${chunkEntities.size} ${if (chunkEntities.size == 1) "part" else "parts"}"
            )
        }

        log(
            action = if (isVault) "Vault Encrypted Upload" else "File Uploaded",
            detail = "$fileName (${Formatters.formatBytes(totalBytesRead)}, ${chunkEntities.size} chunk(s)) via $modeLabel",
            level = "SUCCESS",
            fileId = fileId
        )
    }

    suspend fun reassembleFileForPreview(
        file: FileEntity,
        resolvedName: String,
        vaultKey: SecretKey?
    ): File = withContext(Dispatchers.IO) {
        val outFile = File(previewCacheDir, "${file.id}_$resolvedName")
        if (outFile.exists() && !file.isEncrypted && outFile.length() == file.sizeBytes) {
            return@withContext outFile
        }
        FileOutputStream(outFile).use { output ->
            streamReassemble(file, resolvedName, vaultKey, output)
        }
        outFile
    }

    suspend fun exportReassembledFileToUri(
        file: FileEntity,
        resolvedName: String,
        destUri: Uri,
        vaultKey: SecretKey?
    ) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(destUri)?.use { output ->
            streamReassemble(file, resolvedName, vaultKey, output)
        } ?: throw IllegalStateException("Unable to open destination output stream.")
    }

    private suspend fun streamReassemble(
        file: FileEntity,
        resolvedName: String,
        vaultKey: SecretKey?,
        output: OutputStream
    ) {
        val chunks = dao.getChunksForFile(file.id).sortedBy { it.chunkIndex }
        if (chunks.isEmpty()) throw IllegalStateException("No chunks found for ${file.name}")

        val settings = prefs.settingsFlow.first()
        val taskId = UUID.randomUUID().toString()
        val total = chunks.sumOf { it.sizeBytes }.coerceAtLeast(1L)

        addOrUpdateTask(
            TransferTask(
                id = taskId,
                fileName = resolvedName,
                direction = TransferDirection.DOWNLOAD,
                status = TransferStatus.RUNNING,
                totalBytes = total,
                currentChunk = 1,
                totalChunks = chunks.size,
                modeLabel = if (file.isEncrypted) "AES-256 Decrypt" else "Merge Chunks",
                detailMessage = "Reassembling ${chunks.size} chunk(s)..."
            )
        )

        var processed = 0L
        val startNs = System.nanoTime()
        val buf = ByteArray(64 * 1024)

        try {
            chunks.forEachIndexed { idx, chunk ->
                if (cancelledTaskIds.contains(taskId)) {
                    throw IllegalStateException("Download cancelled")
                }

                updateTask(taskId) {
                    it.copy(
                        currentChunk = idx + 1,
                        detailMessage = "Preparing chunk ${idx + 1}/${chunks.size}..."
                    )
                }
                val activeFile = resolveOrRecoverChunkFile(file, chunk, settings)
                    ?: throw IllegalStateException(
                        if (!chunk.telegramFileId.isNullOrBlank() || !file.telegramFileId.isNullOrBlank()) {
                            "Chunk ${idx + 1} is not on device. Connect your Telegram Bot Token & Channel ID in Backup tab to load it."
                        } else {
                            "This file's local copy is no longer on this device."
                        }
                    )

                if (chunk.isEncrypted) {
                    val key = if (file.isVault) {
                        vaultKey ?: throw IllegalStateException("Vault key required to decrypt.")
                    } else {
                        KeystoreSecretStore.getFilesMasterKey()
                    }
                    val iv = chunk.ivBase64 ?: throw IllegalStateException("Missing IV on encrypted chunk.")
                    val written = VaultCryptoManager.decryptChunkToStream(activeFile, iv, key, output)
                    processed += written
                } else {
                    FileInputStream(activeFile).use { input ->
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            processed += n
                        }
                    }
                }

                val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                updateTask(taskId) {
                    it.copy(
                        processedBytes = processed.coerceAtMost(total),
                        currentChunk = idx + 1,
                        speedBytesPerSec = processed / elapsedSec,
                        detailMessage = "Chunk ${idx + 1}/${chunks.size} merged"
                    )
                }
            }

            updateTask(taskId) {
                it.copy(
                    status = TransferStatus.COMPLETED,
                    processedBytes = total,
                    currentChunk = chunks.size,
                    detailMessage = "Reassembled ${chunks.size} chunk(s)"
                )
            }
            log(
                action = "File Reassembled",
                detail = "$resolvedName (${chunks.size} chunk(s)) merged successfully.",
                level = "SUCCESS",
                fileId = file.id
            )
        } catch (e: Exception) {
            updateTask(taskId) {
                it.copy(status = TransferStatus.FAILED, errorMessage = e.localizedMessage, detailMessage = "Failed")
            }
            throw e
        }
    }

    suspend fun moveFileToVault(file: FileEntity, vaultKey: SecretKey) = withContext(Dispatchers.IO) {
        if (file.isVault && file.isEncrypted) return@withContext
        val chunks = dao.getChunksForFile(file.id).sortedBy { it.chunkIndex }
        val updatedChunks = mutableListOf<ChunkEntity>()
        val fileDir = File(chunksRootDir, file.id).apply { mkdirs() }

        for (chunk in chunks) {
            val srcFile = chunk.localPath?.let { File(it) }?.takeIf { it.exists() }
                ?: throw IllegalStateException("Local chunk missing for encryption.")
            val encFile = File(fileDir, "part_%03d.enc".format(chunk.chunkIndex))
            val encRes = VaultCryptoManager.encryptFileToChunk(srcFile, encFile, vaultKey)
            if (srcFile.absolutePath != encFile.absolutePath) srcFile.delete()
            updatedChunks += chunk.copy(
                localPath = encFile.absolutePath,
                sizeBytes = encFile.length(),
                isEncrypted = true,
                ivBase64 = encRes.ivBase64
            )
        }

        val metaJson = JSONObject().apply {
            put("name", file.name)
            put("mimeType", file.mimeType)
        }.toString()
        val (cipherMeta, metaIv) = VaultCryptoManager.encryptString(metaJson, vaultKey)

        dao.upsertChunks(updatedChunks)
        dao.upsertFile(
            file.copy(
                name = "vault_${file.id.take(8)}.enc",
                mimeType = "application/octet-stream",
                folderId = null,
                isVault = true,
                isEncrypted = true,
                encryptedMeta = cipherMeta,
                encryptedMetaIv = metaIv,
                storageMode = "ENCRYPTED_VAULT",
                updatedAt = System.currentTimeMillis()
            )
        )
        log("Moved to Vault", "Encrypted ${file.name} with streaming AES-256-GCM.", "SUCCESS", file.id)
    }

    suspend fun removeFileFromVault(
        file: FileEntity,
        resolvedName: String,
        resolvedMime: String,
        vaultKey: SecretKey
    ) = withContext(Dispatchers.IO) {
        val chunks = dao.getChunksForFile(file.id).sortedBy { it.chunkIndex }
        val updatedChunks = mutableListOf<ChunkEntity>()
        val fileDir = File(chunksRootDir, file.id).apply { mkdirs() }

        for (chunk in chunks) {
            val encFile = chunk.localPath?.let { File(it) }?.takeIf { it.exists() }
                ?: throw IllegalStateException("Encrypted chunk missing.")
            val iv = chunk.ivBase64 ?: throw IllegalStateException("Missing IV.")
            val plainFile = File(fileDir, "part_%03d.bin".format(chunk.chunkIndex))
            FileOutputStream(plainFile).use { out ->
                VaultCryptoManager.decryptChunkToStream(encFile, iv, vaultKey, out)
            }
            if (encFile.absolutePath != plainFile.absolutePath) encFile.delete()
            updatedChunks += chunk.copy(
                localPath = plainFile.absolutePath,
                sizeBytes = plainFile.length(),
                isEncrypted = false,
                ivBase64 = null
            )
        }

        dao.upsertChunks(updatedChunks)
        dao.upsertFile(
            file.copy(
                name = resolvedName,
                mimeType = resolvedMime,
                folderId = null,
                isVault = false,
                isEncrypted = false,
                encryptedMeta = null,
                encryptedMetaIv = null,
                storageMode = if (file.telegramFileId != null) "TELEGRAM_SYNCED" else "LOCAL_FALLBACK",
                updatedAt = System.currentTimeMillis()
            )
        )
        log("Restored from Vault", "Decrypted $resolvedName back to Drive.", "INFO", file.id)
    }

    suspend fun createFolder(name: String, parentId: String?, colorKey: String) {
        val now = System.currentTimeMillis()
        val folder = FolderEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            parentId = parentId,
            colorKey = colorKey,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertFolder(folder)
        log("Folder Created", "Created '${folder.name}'", "INFO")
    }

    suspend fun renameFolder(folder: FolderEntity, newName: String, newColorKey: String) {
        dao.updateFolder(
            folder.copy(
                name = newName.trim(),
                colorKey = newColorKey,
                updatedAt = System.currentTimeMillis()
            )
        )
        log("Folder Updated", "Updated '${newName.trim()}'", "INFO")
    }

    suspend fun toggleFolderStar(folder: FolderEntity) {
        dao.updateFolder(folder.copy(isStarred = !folder.isStarred, updatedAt = System.currentTimeMillis()))
    }

    suspend fun moveFolder(folder: FolderEntity, newParentId: String?) {
        if (folder.id == newParentId) return
        dao.updateFolder(folder.copy(parentId = newParentId, updatedAt = System.currentTimeMillis()))
    }

    suspend fun trashFolders(folders: List<FolderEntity>) {
        val now = System.currentTimeMillis()
        folders.forEach { dao.updateFolder(it.copy(isTrashed = true, trashedAt = now)) }
        log("Moved to Trash", "${folders.size} folder(s) moved to Trash", "INFO")
    }

    suspend fun restoreFolders(folders: List<FolderEntity>) {
        folders.forEach { dao.updateFolder(it.copy(isTrashed = false, trashedAt = null)) }
        log("Restored", "${folders.size} folder(s) restored from Trash", "INFO")
    }

    suspend fun deleteFoldersPermanently(folders: List<FolderEntity>) = withContext(Dispatchers.IO) {
        val allFiles = dao.getAllFilesOnce()
        val allFolders = dao.getAllFoldersOnce()
        folders.forEach { root ->
            val descFolderIds = collectDescendantFolderIds(root.id, allFolders)
            allFiles.filter { it.folderId in descFolderIds }.forEach { deleteFilePermanently(it) }
            descFolderIds.forEach { dao.deleteFolderById(it) }
        }
        log("Deleted Permanently", "${folders.size} folder(s) permanently erased", "WARN")
    }

    private fun collectDescendantFolderIds(rootId: String, allFolders: List<FolderEntity>): Set<String> {
        val result = mutableSetOf(rootId)
        val queue = ArrayDeque<String>()
        queue.add(rootId)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            allFolders.filter { it.parentId == current }.forEach { child ->
                if (result.add(child.id)) queue.add(child.id)
            }
        }
        return result
    }

    suspend fun renameFile(file: FileEntity, newName: String, vaultKey: SecretKey?) {
        if (file.isEncrypted && vaultKey != null && file.encryptedMeta != null && file.encryptedMetaIv != null) {
            val decryptedJson = JSONObject(VaultCryptoManager.decryptString(file.encryptedMeta, file.encryptedMetaIv, vaultKey))
            decryptedJson.put("name", newName.trim())
            val (newMeta, newIv) = VaultCryptoManager.encryptString(decryptedJson.toString(), vaultKey)
            dao.upsertFile(file.copy(encryptedMeta = newMeta, encryptedMetaIv = newIv, updatedAt = System.currentTimeMillis()))
        } else {
            dao.upsertFile(file.copy(name = newName.trim(), updatedAt = System.currentTimeMillis()))
        }
        log("File Renamed", "Renamed file to '${newName.trim()}'", "INFO", file.id)
    }

    suspend fun toggleFileStar(file: FileEntity) {
        dao.upsertFile(file.copy(isStarred = !file.isStarred, updatedAt = System.currentTimeMillis()))
    }

    suspend fun archiveFiles(files: List<FileEntity>, archived: Boolean) {
        val now = System.currentTimeMillis()
        files.forEach { dao.upsertFile(it.copy(isArchived = archived, updatedAt = now)) }
        log(
            action = if (archived) "Moved to Archive" else "Unarchived",
            detail = "${files.size} item(s) ${if (archived) "archived from Photos timeline" else "restored to Photos timeline"}.",
            level = "INFO"
        )
    }

    suspend fun updateFileCaption(file: FileEntity, caption: String) {
        dao.upsertFile(file.copy(caption = caption.trim(), updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveEditedPhotoBytes(
        originalFile: FileEntity,
        editedBytes: ByteArray
    ): FileEntity = withContext(Dispatchers.IO) {
        val baseName = originalFile.name.substringBeforeLast('.', originalFile.name)
        val newName = "${baseName}_edited_${System.currentTimeMillis() % 10000}.jpg"
        val saved = saveRawBytesAsFile(
            name = newName,
            mimeType = "image/jpeg",
            bytes = editedBytes,
            folderId = originalFile.folderId,
            chunkSizeBytes = 20L * 1024L * 1024L,
            isStarred = originalFile.isStarred,
            caption = originalFile.caption,
            createdAt = System.currentTimeMillis()
        )
        log("Photo Edited", "Saved edited copy '$newName' (${Formatters.formatBytes(editedBytes.size.toLong())}).", "SUCCESS", saved.id)
        saved
    }

    suspend fun createCollageFromFiles(files: List<FileEntity>): Result<FileEntity> = withContext(Dispatchers.IO) {
        try {
            val selected = files.take(4)
            if (selected.size < 2) {
                return@withContext Result.failure(IllegalArgumentException("Select at least 2 photos to create a collage."))
            }
            val bitmaps = mutableListOf<Bitmap>()
            for (entity in selected) {
                val part = File(chunksRootDir, "${entity.id}/part_000.bin")
                if (part.exists()) {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeFile(part.absolutePath, opts)?.let { bitmaps.add(it) }
                }
            }
            if (bitmaps.size < 2) {
                bitmaps.forEach { it.recycle() }
                return@withContext Result.failure(IllegalStateException("Could not decode enough local photos for collage."))
            }

            val size = 1440
            val gap = 18
            val bg = Color.parseColor("#FFFFFF")
            val canvasBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(canvasBmp)
            canvas.drawColor(bg)

            val slots: List<RectF> = when (bitmaps.size) {
                2 -> listOf(
                    RectF(gap.toFloat(), gap.toFloat(), (size / 2f) - gap / 2f, (size - gap).toFloat()),
                    RectF((size / 2f) + gap / 2f, gap.toFloat(), (size - gap).toFloat(), (size - gap).toFloat())
                )
                3 -> listOf(
                    RectF(gap.toFloat(), gap.toFloat(), (size / 2f) - gap / 2f, (size - gap).toFloat()),
                    RectF((size / 2f) + gap / 2f, gap.toFloat(), (size - gap).toFloat(), (size / 2f) - gap / 2f),
                    RectF((size / 2f) + gap / 2f, (size / 2f) + gap / 2f, (size - gap).toFloat(), (size - gap).toFloat())
                )
                else -> listOf(
                    RectF(gap.toFloat(), gap.toFloat(), (size / 2f) - gap / 2f, (size / 2f) - gap / 2f),
                    RectF((size / 2f) + gap / 2f, gap.toFloat(), (size - gap).toFloat(), (size / 2f) - gap / 2f),
                    RectF(gap.toFloat(), (size / 2f) + gap / 2f, (size / 2f) - gap / 2f, (size - gap).toFloat()),
                    RectF((size / 2f) + gap / 2f, (size / 2f) + gap / 2f, (size - gap).toFloat(), (size - gap).toFloat())
                )
            }

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            slots.forEachIndexed { idx, dst ->
                val srcBmp = bitmaps[idx]
                val srcRatio = srcBmp.width.toFloat() / srcBmp.height.toFloat()
                val dstRatio = dst.width() / dst.height()
                val srcRect = if (srcRatio > dstRatio) {
                    val cropW = (srcBmp.height * dstRatio).toInt()
                    val left = (srcBmp.width - cropW) / 2
                    Rect(left, 0, left + cropW, srcBmp.height)
                } else {
                    val cropH = (srcBmp.width / dstRatio).toInt()
                    val top = (srcBmp.height - cropH) / 2
                    Rect(0, top, srcBmp.width, top + cropH)
                }
                canvas.save()
                val path = android.graphics.Path().apply {
                    addRoundRect(dst, 28f, 28f, android.graphics.Path.Direction.CW)
                }
                canvas.clipPath(path)
                canvas.drawBitmap(srcBmp, srcRect, dst, paint)
                canvas.restore()
            }
            bitmaps.forEach { it.recycle() }

            val bytes = ByteArrayOutputStream().use { out ->
                canvasBmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
                canvasBmp.recycle()
                out.toByteArray()
            }

            val collageName = "Collage_${System.currentTimeMillis() % 100000}.jpg"
            val saved = saveRawBytesAsFile(
                name = collageName,
                mimeType = "image/jpeg",
                bytes = bytes,
                folderId = selected.first().folderId,
                chunkSizeBytes = 20L * 1024L * 1024L,
                isStarred = true,
                caption = "Created from ${selected.size} photos",
                createdAt = System.currentTimeMillis()
            )
            log("Collage Created", "Built '$collageName' from ${selected.size} photos.", "SUCCESS", saved.id)
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setGalleryColumns(columns: Int) = prefs.setGalleryColumns(columns)

    suspend fun moveFiles(files: List<FileEntity>, targetFolderId: String?) {
        val now = System.currentTimeMillis()
        files.forEach { dao.upsertFile(it.copy(folderId = targetFolderId, updatedAt = now)) }
        log("Files Moved", "Moved ${files.size} file(s)", "INFO")
    }

    suspend fun trashFiles(files: List<FileEntity>) {
        val now = System.currentTimeMillis()
        files.forEach { dao.upsertFile(it.copy(isTrashed = true, trashedAt = now)) }
        log("Moved to Trash", "${files.size} file(s) moved to Trash", "INFO")
    }

    suspend fun restoreFiles(files: List<FileEntity>) {
        files.forEach { dao.upsertFile(it.copy(isTrashed = false, trashedAt = null)) }
        log("Restored", "${files.size} file(s) restored", "INFO")
    }

    suspend fun deleteFilePermanently(file: FileEntity) = withContext(Dispatchers.IO) {
        File(chunksRootDir, file.id).deleteRecursively()
        previewCacheDir.listFiles()?.filter { it.name.startsWith("${file.id}_") }?.forEach { it.delete() }
        dao.deleteChunksForFile(file.id)
        dao.deleteFileById(file.id)
    }

    suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        val trashedFiles = dao.getAllFilesOnce().filter { it.isTrashed }
        val trashedFolders = dao.getAllFoldersOnce().filter { it.isTrashed }
        trashedFiles.forEach { deleteFilePermanently(it) }
        deleteFoldersPermanently(trashedFolders)
        log("Trash Emptied", "Removed ${trashedFiles.size} file(s) and ${trashedFolders.size} folder(s)", "WARN")
    }

    suspend fun restoreAllTrash(): Int = withContext(Dispatchers.IO) {
        val trashedFiles = dao.getAllFilesOnce().filter { it.isTrashed }
        val trashedFolders = dao.getAllFoldersOnce().filter { it.isTrashed }
        if (trashedFiles.isNotEmpty()) restoreFiles(trashedFiles)
        if (trashedFolders.isNotEmpty()) restoreFolders(trashedFolders)
        val total = trashedFiles.size + trashedFolders.size
        if (total > 0) {
            log("Trash Restored", "Restored $total item(s) from Recycle bin.", "SUCCESS")
        }
        total
    }

    suspend fun computePreviewCacheBytes(): Long = withContext(Dispatchers.IO) {
        if (!previewCacheDir.exists()) return@withContext 0L
        previewCacheDir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    suspend fun clearPreviewCache(): Long = withContext(Dispatchers.IO) {
        var cleared = 0L
        if (previewCacheDir.exists()) {
            previewCacheDir.walkTopDown()
                .filter { it.isFile }
                .forEach { f ->
                    val len = f.length()
                    if (f.delete()) cleared += len
                }
        }
        if (cleared > 0L) {
            log("Download Cache Cleared", "Cleared ${Formatters.formatBytes(cleared)} from local preview cache.", "INFO")
        }
        cleared
    }

    // Telegram Account (Saved Messages / TDLib) Helpers
    suspend fun restoreTelegramAccountIfSaved() = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val apiId = com.example.data.telegram.TelegramBuildCredentials.resolveApiId(savedFallback = settings.telegramApiId)
        val apiHash = com.example.data.telegram.TelegramBuildCredentials.resolveApiHash(savedFallback = settings.telegramApiHash)
        if (apiId > 0 && apiHash.isNotBlank()) {
            accountClient.restoreIfSessionExists(apiId, apiHash)
        }
    }

    suspend fun startTelegramAccountLogin(): Result<Unit> {
        val settings = prefs.settingsFlow.first()
        val apiId = com.example.data.telegram.TelegramBuildCredentials.resolveApiId(savedFallback = settings.telegramApiId)
        val apiHash = com.example.data.telegram.TelegramBuildCredentials.resolveApiHash(savedFallback = settings.telegramApiHash)
        return accountClient.start(apiId, apiHash)
    }

    suspend fun startTelegramAccountLogin(apiId: Int, apiHash: String): Result<Unit> {
        prefs.setTelegramApiCredentials(apiId.toString(), apiHash)
        return accountClient.start(apiId, apiHash)
    }

    suspend fun submitTelegramPhone(phone: String): Result<Unit> =
        accountClient.submitPhoneNumber(phone)

    suspend fun submitTelegramCode(code: String): Result<Unit> =
        accountClient.submitAuthCode(code)

    suspend fun submitTelegramPassword(password: String): Result<Unit> =
        accountClient.submitPassword(password)

    suspend fun resendTelegramCode(): Result<Unit> =
        accountClient.resendAuthCode()

    suspend fun persistTelegramAccountReady(state: TelegramAccountAuthState.Ready) {
        prefs.setTelegramAccountSession(
            userId = state.userId,
            displayName = state.displayName,
            username = state.username,
            phone = state.phone,
            connected = true
        )
        val current = prefs.settingsFlow.first()
        if (!current.isBotApiConfigured) {
            prefs.setCloudBackendMode(UserSettings.MODE_ACCOUNT_SAVED)
        }
        log(
            action = "Telegram Account Connected",
            detail = "Signed in as ${state.displayName} (Saved Messages ready).",
            level = "SUCCESS"
        )
    }

    suspend fun logoutTelegramAccount() {
        accountClient.logOut()
        prefs.clearTelegramAccountSession()
        val current = prefs.settingsFlow.first()
        if (current.isBotApiConfigured && current.cloudBackendMode != UserSettings.MODE_BOT_API) {
            prefs.setCloudBackendMode(UserSettings.MODE_BOT_API)
        }
        log(
            action = "Telegram Account Signed Out",
            detail = "Cleared Saved Messages session from this device.",
            level = "INFO"
        )
    }

    suspend fun setCloudBackendMode(mode: String) {
        prefs.setCloudBackendMode(mode)
    }

    suspend fun syncMediaFromSavedMessages(
        onProgress: (done: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> }
    ): Result<TelegramChannelSyncSummary> = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        if (!settings.isAccountConfigured && !accountClient.isReady) {
            return@withContext Result.failure(
                IllegalStateException("Log into your Telegram account first to sync Saved Messages.")
            )
        }
        if (!accountClient.isReady) {
            val apiId = com.example.data.telegram.TelegramBuildCredentials.resolveApiId(savedFallback = settings.telegramApiId)
            val apiHash = com.example.data.telegram.TelegramBuildCredentials.resolveApiHash(savedFallback = settings.telegramApiHash)
            if (apiId > 0 && apiHash.isNotBlank()) {
                accountClient.restoreIfSessionExists(apiId, apiHash)
            }
            if (!accountClient.isReady) {
                return@withContext Result.failure(
                    IllegalStateException("Saved Messages session is still connecting. Please try again in a moment.")
                )
            }
        }

        val listRes = accountClient.listSavedMessagesFiles(maxMessagesToScan = 300)
        val items = listRes.getOrElse { return@withContext Result.failure(it) }
        val existingFiles = dao.getAllFilesOnce()
        val existingSavedMsgIds = existingFiles.mapNotNull { it.savedMessageId }.toMutableSet()
        val existingSavedRemoteIds = existingFiles.mapNotNull { it.savedRemoteFileId }.toMutableSet()

        if (items.isEmpty()) {
            prefs.setLastSavedMsgSyncAt(System.currentTimeMillis())
            return@withContext Result.success(
                TelegramChannelSyncSummary(0, 0, 0, 0, 0, "Saved Messages")
            )
        }

        var imported = 0
        var skipped = 0
        var failed = 0

        items.forEachIndexed { idx, item ->
            onProgress(idx, items.size, item.fileName)
            if (item.messageId in existingSavedMsgIds || item.remoteFileId in existingSavedRemoteIds) {
                skipped++
                return@forEachIndexed
            }

            val fileId = UUID.randomUUID().toString()
            val dir = File(chunksRootDir, fileId).apply { mkdirs() }
            val dest = File(dir, "part_000.bin")
            val taskId = UUID.randomUUID().toString()

            addOrUpdateTask(
                TransferTask(
                    id = taskId,
                    fileName = item.fileName,
                    direction = TransferDirection.DOWNLOAD,
                    status = TransferStatus.RUNNING,
                    totalBytes = item.fileSize.coerceAtLeast(1L),
                    processedBytes = 0L,
                    currentChunk = 1,
                    totalChunks = 1,
                    modeLabel = "Saved Messages",
                    detailMessage = "Downloading from Saved Messages..."
                )
            )

            val ok = accountClient.downloadSavedMessageFile(
                remoteFileId = item.remoteFileId,
                tdFileId = item.tdFileId,
                destination = dest,
                onProgress = { dl, total ->
                    updateTask(taskId) {
                        it.copy(
                            processedBytes = dl,
                            totalBytes = if (total > 0L) total else it.totalBytes
                        )
                    }
                }
            )

            if (!ok || !dest.exists() || dest.length() <= 0L) {
                failed++
                dest.delete()
                dir.delete()
                updateTask(taskId) {
                    it.copy(status = TransferStatus.FAILED, detailMessage = "Download failed")
                }
                return@forEachIndexed
            }

            val actualSize = dest.length()
            val sha = computeFileSha256(dest)
            var thumbPath: String? = null
            if (item.mimeType.startsWith("image/", ignoreCase = true)) {
                val thumbDest = File(thumbsRootDir, "${fileId}_thumb.jpg")
                TelegramBotClient.generateThumbnailFile(dest, thumbDest)?.let {
                    thumbPath = it.absolutePath
                }
            }
            val createdMs = if (item.dateSeconds > 0L) item.dateSeconds * 1000L else System.currentTimeMillis()
            val nowMs = System.currentTimeMillis()

            dao.upsertFile(
                FileEntity(
                    id = fileId,
                    name = item.fileName,
                    mimeType = item.mimeType,
                    sizeBytes = actualSize,
                    folderId = null,
                    isSplit = false,
                    chunkCount = 1,
                    chunkSizeBytes = actualSize.coerceAtLeast(1L),
                    savedMessageId = item.messageId,
                    savedRemoteFileId = item.remoteFileId,
                    savedTdFileId = item.tdFileId,
                    storageMode = "TELEGRAM_SAVED_MESSAGES",
                    sha256 = sha,
                    caption = item.caption,
                    thumbnailLocalPath = thumbPath,
                    isVerified = true,
                    createdAt = createdMs,
                    updatedAt = nowMs
                )
            )
            dao.upsertChunks(
                listOf(
                    ChunkEntity(
                        id = UUID.randomUUID().toString(),
                        fileId = fileId,
                        chunkIndex = 0,
                        sizeBytes = actualSize,
                        localPath = dest.absolutePath,
                        savedMessageId = item.messageId,
                        savedRemoteFileId = item.remoteFileId,
                        savedTdFileId = item.tdFileId,
                        sha256 = sha,
                        isEncrypted = false,
                        uploadStatus = "COMPLETED"
                    )
                )
            )
            existingSavedMsgIds += item.messageId
            existingSavedRemoteIds += item.remoteFileId
            imported++
            updateTask(taskId) {
                it.copy(status = TransferStatus.COMPLETED, processedBytes = actualSize, detailMessage = "Synced from Saved Messages")
            }
        }

        prefs.setLastSavedMsgSyncAt(System.currentTimeMillis())
        onProgress(items.size, items.size, "")
        log(
            action = "Saved Messages Sync",
            detail = "Imported $imported new file(s), $skipped existing, $failed failed.",
            level = if (failed == 0) "SUCCESS" else "WARN"
        )
        Result.success(
            TelegramChannelSyncSummary(
                importedCount = imported,
                skippedExistingCount = skipped,
                skippedTooLargeCount = 0,
                failedCount = failed,
                totalFoundCount = items.size,
                matchedChatTitle = "Saved Messages"
            )
        )
    }

    // Telegram & Backup Index
    suspend fun testTelegramConnection(
        token: String,
        chatId: String,
        customBaseUrl: String? = null
    ): TelegramConnectionResult {
        val res = telegramClient.testConnection(
            botToken = token,
            chatId = chatId,
            baseUrl = customBaseUrl?.ifBlank { null }
        )
        log(
            action = "Telegram Connection Test",
            detail = res.message,
            level = if (res.ok) "SUCCESS" else "ERROR"
        )
        return res
    }

    suspend fun exportBackupIndexJson(): String = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val json = IndexBackupManager.exportToJson(
            folders = dao.getAllFoldersOnce(),
            files = dao.getAllFilesOnce(),
            chunks = dao.getAllChunksOnce(),
            telegramChatId = settings.telegramChatId
        )
        log("Backup Index Exported", "Generated portable JSON index.", "SUCCESS")
        json
    }

    suspend fun sendBackupIndexToTelegram(): Result<String> = sendEncryptedIndexBackupAndPin()

    suspend fun sendEncryptedIndexBackupAndPin(): Result<String> = withContext(Dispatchers.IO) {
        val tempFile = File(previewCacheDir, "telefy_encrypted_index_${System.currentTimeMillis()}.json")
        try {
            val settings = prefs.settingsFlow.first()
            if (!settings.isBotApiConfigured) {
                return@withContext Result.failure(
                    IllegalStateException("Configure Telegram Bot Token & Chat ID first to pin an index backup.")
                )
            }
            val masterKey = KeystoreSecretStore.getFilesMasterKeyOrNull()
                ?: return@withContext Result.failure(
                    IllegalStateException("Device security keystore is unavailable. Export a plain JSON backup instead.")
                )
            val customBaseUrl = settings.customBotApiUrl.ifBlank { null }
            val rawJson = exportBackupIndexJson()
            val encryptedEnvelope = IndexBackupManager.encryptIndexJson(
                plainJson = rawJson,
                key = masterKey
            )
            tempFile.parentFile?.mkdirs()
            tempFile.writeText(encryptedEnvelope, Charsets.UTF_8)
            val res = telegramClient.sendDocumentWithRetry(
                botToken = settings.telegramBotToken,
                chatId = settings.telegramChatId,
                file = tempFile,
                uploadFileName = "telefy_index_enc_${System.currentTimeMillis()}.json",
                caption = "Telefy Encrypted Room Index Backup (AES-256-GCM)",
                baseUrl = customBaseUrl,
                maxAttempts = 3
            )
            if (!res.ok) {
                log("Index Sync Failed", res.error ?: "Unknown error", "ERROR")
                return@withContext Result.failure(
                    IllegalStateException(res.error ?: "Index upload failed")
                )
            }

            val msgId = res.messageId ?: 0L
            val pinResult = if (msgId > 0L) {
                telegramClient.pinChatMessageDetailed(
                    botToken = settings.telegramBotToken,
                    chatId = settings.telegramChatId,
                    messageId = msgId,
                    baseUrl = customBaseUrl
                )
            } else {
                com.example.data.telegram.TelegramPinResult(
                    ok = false,
                    error = "Upload response did not include a message_id."
                )
            }
            prefs.setLastPinnedIndexBackup(msgId, System.currentTimeMillis())
            if (pinResult.ok) {
                log(
                    action = "Encrypted Index Backed Up",
                    detail = "Uploaded AES-256-GCM index (msg #$msgId, pinned=true).",
                    level = "SUCCESS"
                )
                Result.success("Encrypted index backed up & pinned in Telegram (msg #$msgId)")
            } else {
                val pinReason = pinResult.error ?: "Unknown pin error"
                log(
                    action = "Index Uploaded (Pin Failed)",
                    detail = "Uploaded msg #$msgId, pin rejected: $pinReason",
                    level = "WARNING"
                )
                val hint = if (
                    pinReason.contains("rights", ignoreCase = true) ||
                    pinReason.contains("admin", ignoreCase = true) ||
                    pinReason.contains("pin", ignoreCase = true) ||
                    pinResult.errorCode == 400 ||
                    pinResult.errorCode == 403
                ) {
                    " Give your bot 'Pin messages' / 'Edit messages' admin permission in the channel."
                } else {
                    ""
                }
                Result.success("Index uploaded (msg #$msgId), but pin failed: $pinReason.$hint")
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: OutOfMemoryError) {
            log("Index Backup OOM", "Index too large to encrypt in memory.", "ERROR")
            Result.failure(
                IllegalStateException("Library index is too large to encrypt in memory. Try exporting JSON backup locally.")
            )
        } catch (e: Exception) {
            log("Index Backup Error", e.localizedMessage ?: e::class.java.simpleName, "ERROR")
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Failed to backup & pin index.")
            )
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    suspend fun restoreFromPinnedTelegramIndex(): Result<BackupIndexImportResult> = withContext(Dispatchers.IO) {
        try {
            val settings = prefs.settingsFlow.first()
            if (!settings.isBotApiConfigured) {
                return@withContext Result.failure(
                    IllegalStateException("Connect Telegram Bot Token & Channel ID first to restore a pinned index.")
                )
            }
            val customBaseUrl = settings.customBotApiUrl.ifBlank { null }
            val fetchRes = telegramClient.fetchPinnedIndexDocument(
                botToken = settings.telegramBotToken,
                chatId = settings.telegramChatId,
                tempDir = previewCacheDir,
                baseUrl = customBaseUrl
            )
            if (!fetchRes.ok || fetchRes.contentText.isNullOrBlank()) {
                return@withContext Result.failure(
                    IllegalStateException(fetchRes.error ?: "No pinned index backup found.")
                )
            }
            val importRes = importBackupIndexJson(fetchRes.contentText)
            if (importRes.isSuccess) {
                // Prefetch small thumbnails best-effort so a single bad file never crashes restore
                runCatching {
                    val filesWithThumbs = dao.getAllFilesOnce().filter {
                        !it.isTrashed && !it.isVault &&
                            !it.thumbnailTelegramFileId.isNullOrBlank() &&
                            it.thumbnailLocalPath.isNullOrBlank()
                    }
                    filesWithThumbs.take(25).forEach { file ->
                        runCatching { ensureThumbnailCached(file) }
                    }
                }
            }
            importRes
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: OutOfMemoryError) {
            log("Index Restore OOM", "Pinned index file exceeded memory limit.", "ERROR")
            Result.failure(
                IllegalStateException("Pinned index backup is too large to restore on this device.")
            )
        } catch (e: Exception) {
            log("Index Restore Error", e.localizedMessage ?: e::class.java.simpleName, "ERROR")
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Failed to restore pinned index.")
            )
        }
    }

    suspend fun importBackupIndexFromUri(uri: Uri): Result<BackupIndexImportResult> = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: return@withContext Result.failure(IllegalStateException("Could not read JSON file."))
            importBackupIndexJson(raw)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            log("Index Import Failed", e.localizedMessage ?: "Invalid JSON format", "ERROR")
            Result.failure(e)
        }
    }

    suspend fun importBackupIndexJson(rawJson: String): Result<BackupIndexImportResult> = withContext(Dispatchers.IO) {
        try {
            val isEncrypted = IndexBackupManager.isEncryptedEnvelope(rawJson)
            val key = if (isEncrypted) {
                KeystoreSecretStore.getFilesMasterKeyOrNull()
                    ?: return@withContext Result.failure(
                        IllegalStateException("Device keystore unavailable to decrypt this index. Use a plain JSON export for cross-device restore.")
                    )
            } else {
                null
            }
            val unwrapped = IndexBackupManager.unwrapOrDecryptIndexJson(
                rawJson = rawJson,
                key = key
            )
            val (folders, files, chunks) = IndexBackupManager.parseFromJson(unwrapped)
            dao.upsertFolders(folders)
            dao.upsertFiles(files)
            dao.upsertChunks(chunks)
            val result = BackupIndexImportResult(folders.size, files.size, chunks.size)
            log(
                action = "Backup Index Imported",
                detail = "Restored ${result.foldersImported} folder(s), ${result.filesImported} file(s), ${result.chunksImported} chunk mapping(s).",
                level = "SUCCESS"
            )
            Result.success(result)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: javax.crypto.AEADBadTagException) {
            log("Index Decrypt Failed", "Hardware key mismatch (different device or reinstall).", "ERROR")
            Result.failure(
                IllegalStateException("Encrypted index could not be decrypted with this device's key (reinstalling generates a new key). Use an exported JSON backup or sync directly from channel.")
            )
        } catch (e: Exception) {
            log("Index Import Failed", e.localizedMessage ?: "Invalid or undecryptable JSON", "ERROR")
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Invalid or undecryptable backup index.")
            )
        }
    }

    suspend fun getFreeSpaceSummary(): FreeSpaceSummary = withContext(Dispatchers.IO) {
        val verifiedFiles = dao.getVerifiedUploadedFiles()
        var reclaimableBytes = 0L
        var fileCount = 0
        for (file in verifiedFiles) {
            val chunks = dao.getChunksForFile(file.id)
            if (chunks.isEmpty() || chunks.any { it.telegramFileId.isNullOrBlank() }) continue
            var fileBytes = 0L
            for (chunk in chunks) {
                val f = chunk.localPath?.let { File(it) }?.takeIf { it.exists() && it.isFile }
                if (f != null) fileBytes += f.length()
            }
            if (fileBytes > 0L) {
                reclaimableBytes += fileBytes
                fileCount++
            }
        }
        FreeSpaceSummary(fileCount = fileCount, reclaimableBytes = reclaimableBytes)
    }

    suspend fun freeUpVerifiedLocalCopies(): FreeSpaceSummary = withContext(Dispatchers.IO) {
        val verifiedFiles = dao.getVerifiedUploadedFiles()
        var freedBytes = 0L
        var freedFiles = 0
        for (file in verifiedFiles) {
            val chunks = dao.getChunksForFile(file.id)
            if (chunks.isEmpty() || chunks.any { it.telegramFileId.isNullOrBlank() }) continue
            var deletedAny = false
            val updatedChunks = chunks.map { chunk ->
                val localFile = chunk.localPath?.let { File(it) }
                if (localFile != null && localFile.exists()) {
                    val len = localFile.length()
                    if (localFile.delete()) {
                        freedBytes += len
                        deletedAny = true
                        chunk.copy(localPath = null)
                    } else chunk
                } else chunk
            }
            if (deletedAny) {
                dao.upsertChunks(updatedChunks)
                freedFiles++
            }
        }
        if (freedFiles > 0) {
            log(
                action = "Space Freed",
                detail = "Removed local copies for $freedFiles verified file(s), freeing ${Formatters.formatBytes(freedBytes)}.",
                level = "SUCCESS"
            )
        }
        FreeSpaceSummary(fileCount = freedFiles, reclaimableBytes = freedBytes)
    }

    suspend fun exportActivityLogsToText(): String = withContext(Dispatchers.IO) {
        val logs = dao.getAllActivityLogsOnce()
        buildString {
            appendLine("=== Telefy Photos Activity Log ===")
            appendLine("Exported: ${Formatters.formatDateTime(System.currentTimeMillis())}")
            appendLine("Total Entries: ${logs.size}")
            appendLine()
            logs.forEach { entry ->
                appendLine("[${Formatters.formatDateTime(entry.timestamp)}] [${entry.level}] ${entry.action} — ${entry.detail}")
            }
        }
    }

    // Preferences & Vault Key
    suspend fun setDarkTheme(enabled: Boolean) = prefs.setDarkTheme(enabled)
    suspend fun setThemeStyle(style: String) = prefs.setThemeStyle(style)
    suspend fun setThemeMode(mode: String) = prefs.setThemeMode(mode)
    suspend fun setDynamicColors(enabled: Boolean) = prefs.setDynamicColors(enabled)
    suspend fun setAnimationsEnabled(enabled: Boolean) = prefs.setAnimationsEnabled(enabled)
    suspend fun setShowFoldersFirst(enabled: Boolean) = prefs.setShowFoldersFirst(enabled)
    suspend fun setShowHiddenFiles(enabled: Boolean) = prefs.setShowHiddenFiles(enabled)
    suspend fun setShowFileExtensions(enabled: Boolean) = prefs.setShowFileExtensions(enabled)
    suspend fun setUseRecycleBin(enabled: Boolean) = prefs.setUseRecycleBin(enabled)
    suspend fun setConfirmBeforeDelete(enabled: Boolean) = prefs.setConfirmBeforeDelete(enabled)
    suspend fun setAppLockEnabled(enabled: Boolean) = prefs.setAppLockEnabled(enabled)
    suspend fun setChunkSizeMb(mb: Int) = prefs.setChunkSizeMb(mb)
    suspend fun setTelegramCredentials(token: String, chatId: String, customBaseUrl: String? = null) {
        prefs.setTelegramCredentials(token, chatId, customBaseUrl)
        log("Telegram Settings Saved", if (token.isNotBlank()) "Telegram Bot API Endpoint encrypted & saved." else "Switched to Local Room Storage.", "INFO")
    }
    suspend fun setCustomBotApiUrl(url: String) = prefs.setCustomBotApiUrl(url)
    suspend fun setWifiOnlyUpload(enabled: Boolean) = prefs.setWifiOnlyUpload(enabled)
    suspend fun setChargingOnlyUpload(enabled: Boolean) = prefs.setChargingOnlyUpload(enabled)
    suspend fun setMobileDataLimitMb(limitMb: Int) = prefs.setMobileDataLimitMb(limitMb)
    suspend fun setEncryptAllFiles(enabled: Boolean) = prefs.setEncryptAllFiles(enabled)
    suspend fun setAppLanguage(langCode: String) = prefs.setAppLanguage(langCode)
    suspend fun setCompressPhotosOnUpload(enabled: Boolean) = prefs.setCompressPhotosOnUpload(enabled)
    suspend fun setAutoBackupEnabled(enabled: Boolean) = prefs.setAutoBackupEnabled(enabled)
    suspend fun setAutoSyncTelegramOnOpen(enabled: Boolean) = prefs.setAutoSyncTelegramOnOpen(enabled)

    data class TelegramChannelSyncSummary(
        val importedCount: Int,
        val skippedExistingCount: Int,
        val skippedTooLargeCount: Int,
        val failedCount: Int,
        val totalFoundCount: Int,
        val matchedChatTitle: String? = null
    )

    suspend fun syncMediaFromTelegramChannel(
        onProgress: (done: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> }
    ): Result<TelegramChannelSyncSummary> = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        if (!settings.isBotApiConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Connect Telegram Bot Token & Channel ID in Cloud tab first.")
            )
        }

        val fetchRes = telegramClient.fetchChannelMediaPosts(
            botToken = settings.telegramBotToken,
            targetChatId = settings.telegramChatId,
            offset = if (settings.lastTelegramUpdateId > 0L) settings.lastTelegramUpdateId + 1L else 0L
        )
        if (!fetchRes.ok) {
            return@withContext Result.failure(
                IllegalStateException(fetchRes.error ?: "Failed to fetch updates from Telegram.")
            )
        }

        val existingFiles = dao.getAllFilesOnce()
        val existingMsgIds = existingFiles.mapNotNull { it.telegramMessageId }.toMutableSet()
        val existingFileIds = existingFiles.mapNotNull { it.telegramFileId }.toMutableSet()

        val maxDownloadBytes = 20L * 1024L * 1024L // Telegram Bot API getFile limit
        var imported = 0
        var skippedExisting = 0
        var skippedTooLarge = 0
        var failed = 0
        var allSucceededWithoutTransientError = true

        val uniquePosts = fetchRes.posts
            .distinctBy { it.fileUniqueId ?: "${it.messageId}_${it.fileId}" }

        if (uniquePosts.isEmpty()) {
            prefs.setLastTelegramSyncAt(System.currentTimeMillis())
            if (fetchRes.highestUpdateId > settings.lastTelegramUpdateId) {
                prefs.setLastTelegramUpdateId(fetchRes.highestUpdateId)
            }
            return@withContext Result.success(
                TelegramChannelSyncSummary(
                    importedCount = 0,
                    skippedExistingCount = 0,
                    skippedTooLargeCount = 0,
                    failedCount = 0,
                    totalFoundCount = 0,
                    matchedChatTitle = fetchRes.matchedChatTitle
                )
            )
        }

        uniquePosts.forEachIndexed { idx, post ->
            onProgress(idx, uniquePosts.size, post.fileName)

            val alreadyExists = (post.fileId in existingFileIds) ||
                (!post.isForwardedFromChannel && post.messageId in existingMsgIds)
            if (alreadyExists) {
                skippedExisting++
                return@forEachIndexed
            }

            if (post.fileSize > maxDownloadBytes) {
                skippedTooLarge++
                return@forEachIndexed
            }

            val fileId = UUID.randomUUID().toString()
            val dir = File(chunksRootDir, fileId).apply { mkdirs() }
            val dest = File(dir, "part_000.bin")
            val taskId = UUID.randomUUID().toString()

            addOrUpdateTask(
                TransferTask(
                    id = taskId,
                    fileName = post.fileName,
                    direction = TransferDirection.DOWNLOAD,
                    status = TransferStatus.RUNNING,
                    totalBytes = post.fileSize.coerceAtLeast(1L),
                    processedBytes = 0L,
                    currentChunk = 1,
                    totalChunks = 1,
                    modeLabel = "TG Sync",
                    detailMessage = "Importing from Telegram channel..."
                )
            )

            val downloaded = telegramClient.downloadFile(
                botToken = settings.telegramBotToken,
                telegramFileId = post.fileId,
                destination = dest,
                onProgress = { read, total ->
                    updateTask(taskId) {
                        it.copy(
                            processedBytes = read,
                            totalBytes = if (total > 0L) total else it.totalBytes
                        )
                    }
                }
            )

            if (!downloaded || !dest.exists() || dest.length() <= 0L) {
                failed++
                allSucceededWithoutTransientError = false
                dest.delete()
                dir.delete()
                updateTask(taskId) {
                    it.copy(
                        status = TransferStatus.FAILED,
                        detailMessage = "Download failed",
                        errorMessage = "Could not download from Telegram"
                    )
                }
                return@forEachIndexed
            }

            val actualSize = dest.length()
            val sha256 = computeFileSha256(dest)
            val createdMs = if (post.dateSeconds > 0L) post.dateSeconds * 1000L else System.currentTimeMillis()
            val nowMs = System.currentTimeMillis()

            val fileEntity = FileEntity(
                id = fileId,
                name = post.fileName,
                mimeType = post.mimeType,
                sizeBytes = actualSize,
                folderId = null,
                isStarred = false,
                isArchived = false,
                isTrashed = false,
                isVault = false,
                isEncrypted = false,
                isSplit = false,
                chunkCount = 1,
                chunkSizeBytes = actualSize.coerceAtLeast(1L),
                telegramFileId = post.fileId,
                telegramMessageId = post.messageId,
                storageMode = "TELEGRAM_SYNCED",
                sha256 = sha256,
                caption = post.caption,
                createdAt = createdMs,
                updatedAt = nowMs
            )

            val chunkEntity = ChunkEntity(
                id = UUID.randomUUID().toString(),
                fileId = fileId,
                chunkIndex = 0,
                sizeBytes = actualSize,
                localPath = dest.absolutePath,
                telegramFileId = post.fileId,
                telegramMessageId = post.messageId,
                sha256 = sha256,
                isEncrypted = false
            )

            dao.upsertFile(fileEntity)
            dao.upsertChunks(listOf(chunkEntity))
            existingFileIds.add(post.fileId)
            existingMsgIds.add(post.messageId)
            imported++

            updateTask(taskId) {
                it.copy(
                    status = TransferStatus.COMPLETED,
                    processedBytes = actualSize,
                    totalBytes = actualSize,
                    detailMessage = "Imported from Telegram"
                )
            }
        }

        prefs.setLastTelegramSyncAt(System.currentTimeMillis())
        if (allSucceededWithoutTransientError && fetchRes.highestUpdateId > settings.lastTelegramUpdateId) {
            prefs.setLastTelegramUpdateId(fetchRes.highestUpdateId)
        }

        onProgress(uniquePosts.size, uniquePosts.size, "")
        log(
            action = "Telegram Channel Sync",
            detail = "Imported $imported new, $skippedExisting already in app, $skippedTooLarge >20MB, $failed failed.",
            level = if (failed == 0) "SUCCESS" else "WARN"
        )

        Result.success(
            TelegramChannelSyncSummary(
                importedCount = imported,
                skippedExistingCount = skippedExisting,
                skippedTooLargeCount = skippedTooLarge,
                failedCount = failed,
                totalFoundCount = uniquePosts.size,
                matchedChatTitle = fetchRes.matchedChatTitle
            )
        )
    }

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun addWatchedFolderUri(uriString: String) = prefs.addWatchedFolderUri(uriString)
    suspend fun removeWatchedFolderUri(uriString: String) = prefs.removeWatchedFolderUri(uriString)
    suspend fun setAutoUploadWatchedFolders(enabled: Boolean) = prefs.setAutoUploadWatchedFolders(enabled)

    data class WatchedFolderScanSummary(
        val newImportedCount: Int,
        val uploadedToTelegramCount: Int,
        val skippedExistingCount: Int,
        val failedCount: Int
    )

    suspend fun scanAndAutoUploadWatchedFolders(
        onProgress: (done: Int, total: Int, currentName: String) -> Unit = { _, _, _ -> }
    ): Result<WatchedFolderScanSummary> = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        if (settings.watchedFolderUris.isEmpty()) {
            return@withContext Result.success(WatchedFolderScanSummary(0, 0, 0, 0))
        }

        val allScanned = settings.watchedFolderUris.flatMap { treeUri ->
            FolderWatcher.scanTreeForMedia(context, treeUri)
        }.distinctBy { it.dedupKey }

        if (allScanned.isEmpty()) {
            prefs.setLastWatchedFolderScanAt(System.currentTimeMillis())
            return@withContext Result.success(WatchedFolderScanSummary(0, 0, 0, 0))
        }

        val seenKeys = settings.seenWatchedDocKeys
        val existingFiles = dao.getAllFilesOnce()
        val existingNameSizePairs = existingFiles.map { "${it.name}|${it.sizeBytes}" }.toMutableSet()
        val existingSha256s = existingFiles.map { it.sha256 }.filter { it.isNotBlank() }.toMutableSet()

        val candidates = allScanned.filter { doc ->
            doc.dedupKey !in seenKeys
        }

        if (candidates.isEmpty()) {
            prefs.setLastWatchedFolderScanAt(System.currentTimeMillis())
            return@withContext Result.success(
                WatchedFolderScanSummary(0, 0, allScanned.size, 0)
            )
        }

        val newSeenKeys = mutableSetOf<String>()
        var imported = 0
        var uploaded = 0
        var skipped = allScanned.size - candidates.size
        var failed = 0
        val customBaseUrl = settings.customBotApiUrl.ifBlank { null }
        val requestedChunkBytes = settings.chunkSizeMb.toLong().coerceAtLeast(1L) * 1024L * 1024L
        val effectiveChunkBytes = TelegramBotClient.clampChunkBytes(requestedChunkBytes, customBaseUrl)

        candidates.forEachIndexed { idx, doc ->
            onProgress(idx, candidates.size, doc.displayName)

            val nameSizeKey = "${doc.displayName}|${doc.sizeBytes}"
            if (nameSizeKey in existingNameSizePairs) {
                newSeenKeys.add(doc.dedupKey)
                skipped++
                return@forEachIndexed
            }

            val fileId = UUID.randomUUID().toString()
            val dir = File(chunksRootDir, fileId).apply { mkdirs() }
            val dest = File(dir, "part_000.bin")

            val copied = try {
                context.contentResolver.openInputStream(doc.uri)?.use { input ->
                    FileOutputStream(dest).use { out ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
                dest.exists() && dest.length() > 0L
            } catch (_: Exception) {
                false
            }

            if (!copied) {
                dest.delete()
                dir.delete()
                failed++
                return@forEachIndexed
            }

            val sha256 = computeFileSha256(dest)
            if (sha256 in existingSha256s) {
                dest.delete()
                dir.delete()
                newSeenKeys.add(doc.dedupKey)
                skipped++
                return@forEachIndexed
            }

            val actualSize = dest.length()
            val nowMs = System.currentTimeMillis()
            val createdMs = if (doc.lastModifiedMs > 0L) doc.lastModifiedMs else nowMs

            // Generate lightweight thumbnail (leaves original file completely untouched)
            var thumbLocalPath: String? = null
            var thumbTgFileId: String? = null
            if (doc.mimeType.startsWith("image/", ignoreCase = true)) {
                val thumbDest = File(thumbsRootDir, "${fileId}_thumb.jpg")
                TelegramBotClient.generateThumbnailFile(dest, thumbDest)?.let { thumb ->
                    thumbLocalPath = thumb.absolutePath
                }
            }

            val chunkList = mutableListOf<ChunkEntity>()
            var firstTgId: String? = null
            var firstMsgId: Long? = null
            var allChunksUploaded = true

            // Split only if larger than effective chunk cap (19 MB on standard Bot API)
            if (actualSize > effectiveChunkBytes) {
                var partIdx = 0
                val partBuf = ByteArray(64 * 1024)
                FileInputStream(dest).use { input ->
                    while (true) {
                        val partFile = File(dir, "part_%03d.bin".format(partIdx))
                        var written = 0L
                        var reachedEof = false
                        FileOutputStream(partFile).use { out ->
                            while (written < effectiveChunkBytes) {
                                val toRead = minOf(partBuf.size.toLong(), effectiveChunkBytes - written).toInt()
                                val n = input.read(partBuf, 0, toRead)
                                if (n <= 0) {
                                    reachedEof = true
                                    break
                                }
                                out.write(partBuf, 0, n)
                                written += n
                            }
                        }
                        if (written <= 0L) {
                            partFile.delete()
                            break
                        }
                        chunkList += ChunkEntity(
                            id = UUID.randomUUID().toString(),
                            fileId = fileId,
                            chunkIndex = partIdx,
                            sizeBytes = written,
                            localPath = partFile.absolutePath,
                            sha256 = computeFileSha256(partFile),
                            isEncrypted = false,
                            uploadStatus = "PENDING"
                        )
                        partIdx++
                        if (reachedEof) break
                    }
                }
                dest.delete()
            } else {
                chunkList += ChunkEntity(
                    id = UUID.randomUUID().toString(),
                    fileId = fileId,
                    chunkIndex = 0,
                    sizeBytes = actualSize,
                    localPath = dest.absolutePath,
                    sha256 = sha256,
                    isEncrypted = false,
                    uploadStatus = "PENDING"
                )
            }

            // Auto-upload directly to Telegram Bot API when configured & within network/data-limit constraints
            val canUploadNow = settings.usesBotApiUpload && checkNetworkAllowance(settings, actualSize) == null
            val finalChunks = if (canUploadNow) {
                val updated = mutableListOf<ChunkEntity>()
                for (chunk in chunkList) {
                    val partFile = chunk.localPath?.let { File(it) }?.takeIf { it.exists() }
                    if (partFile == null) {
                        allChunksUploaded = false
                        updated += chunk.copy(uploadStatus = "FAILED", lastError = "Local chunk missing")
                        continue
                    }
                    val uploadName = if (chunkList.size > 1) "${doc.displayName}.part%03d".format(chunk.chunkIndex) else doc.displayName
                    var retries = chunk.retryCount
                    var lastErr: String? = null
                    val res = sendDocumentWithRetry(
                        botToken = settings.telegramBotToken,
                        chatId = settings.telegramChatId,
                        file = partFile,
                        uploadFileName = uploadName,
                        caption = "Auto-Upload • ${doc.displayName}",
                        baseUrl = customBaseUrl,
                        onAttemptFailed = { attempt, error, _ ->
                            retries = attempt
                            lastErr = error
                        }
                    )
                    if (res.ok && !res.fileId.isNullOrBlank()) {
                        recordUploadDataIfMetered(partFile.length())
                        if (firstTgId == null) {
                            firstTgId = res.fileId
                            firstMsgId = res.messageId
                        }
                        updated += chunk.copy(
                            telegramFileId = res.fileId,
                            telegramMessageId = res.messageId,
                            uploadStatus = "COMPLETED",
                            retryCount = retries,
                            lastError = null
                        )
                    } else {
                        allChunksUploaded = false
                        updated += chunk.copy(
                            uploadStatus = "FAILED",
                            retryCount = retries,
                            lastError = lastErr ?: res.error
                        )
                    }
                }
                if (thumbLocalPath != null && checkNetworkAllowance(settings, 128_000L) == null) {
                    val tFile = File(thumbLocalPath!!)
                    if (tFile.exists() && tFile.length() > 0L) {
                        val tRes = sendDocumentWithRetry(
                            botToken = settings.telegramBotToken,
                            chatId = settings.telegramChatId,
                            file = tFile,
                            uploadFileName = "thumb_${fileId.take(8)}.jpg",
                            caption = "Telefy Thumbnail • ${doc.displayName}",
                            maxAttempts = 2,
                            baseUrl = customBaseUrl
                        )
                        if (tRes.ok && !tRes.fileId.isNullOrBlank()) {
                            thumbTgFileId = tRes.fileId
                            recordUploadDataIfMetered(tFile.length())
                        }
                    }
                }
                updated
            } else {
                allChunksUploaded = false
                chunkList
            }

            val isCloudVerified = allChunksUploaded && firstTgId != null && finalChunks.all { !it.telegramFileId.isNullOrBlank() }
            val fileEntity = FileEntity(
                id = fileId,
                name = doc.displayName,
                mimeType = doc.mimeType,
                sizeBytes = actualSize,
                folderId = null,
                isStarred = false,
                isArchived = false,
                isTrashed = false,
                isVault = false,
                isEncrypted = false,
                isSplit = finalChunks.size > 1,
                chunkCount = finalChunks.size,
                chunkSizeBytes = effectiveChunkBytes,
                telegramFileId = firstTgId,
                telegramMessageId = firstMsgId,
                storageMode = if (isCloudVerified) "TELEGRAM_SYNCED" else "LOCAL_FALLBACK",
                sha256 = sha256,
                caption = "Auto-imported from ${FolderWatcher.extractFolderDisplayName(doc.treeUriString)}",
                thumbnailTelegramFileId = thumbTgFileId,
                thumbnailLocalPath = thumbLocalPath,
                isVerified = isCloudVerified,
                createdAt = createdMs,
                updatedAt = nowMs
            )

            dao.upsertFile(fileEntity)
            dao.upsertChunks(finalChunks)
            existingNameSizePairs.add(nameSizeKey)
            existingSha256s.add(sha256)
            newSeenKeys.add(doc.dedupKey)
            imported++
            if (isCloudVerified) uploaded++
        }

        prefs.addSeenWatchedDocKeys(newSeenKeys)
        prefs.setLastWatchedFolderScanAt(System.currentTimeMillis())
        onProgress(candidates.size, candidates.size, "")

        if (imported > 0 || failed > 0) {
            log(
                action = "Folder Auto-Upload",
                detail = "Imported $imported new file(s), uploaded $uploaded to Telegram, $skipped skipped, $failed failed.",
                level = if (failed == 0) "SUCCESS" else "WARN"
            )
        }

        Result.success(
            WatchedFolderScanSummary(
                newImportedCount = imported,
                uploadedToTelegramCount = uploaded,
                skippedExistingCount = skipped,
                failedCount = failed
            )
        )
    }

    private suspend fun sendDocumentWithRetry(
        botToken: String,
        chatId: String,
        file: File,
        uploadFileName: String,
        caption: String,
        maxAttempts: Int = 4,
        baseUrl: String? = null,
        onAttemptFailed: suspend (attempt: Int, error: String, waitSeconds: Long) -> Unit = { _, _, _ -> }
    ): com.example.data.telegram.TelegramUploadResult {
        return telegramClient.sendDocumentWithRetry(
            botToken = botToken,
            chatId = chatId,
            file = file,
            uploadFileName = uploadFileName,
            caption = caption,
            baseUrl = baseUrl,
            maxAttempts = maxAttempts,
            onAttemptFailed = onAttemptFailed
        )
    }

    suspend fun backupAllPendingPhotos(
        onProgress: (done: Int, total: Int, currentName: String) -> Unit
    ): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        if (!settings.isTelegramConfigured) {
            return@withContext Result.failure(
                IllegalStateException("Connect a Telegram Bot Channel or Telegram Account (Saved Messages) first.")
            )
        }

        val wantBot = settings.usesBotApiUpload
        val wantSaved = settings.usesSavedMessagesUpload && accountClient.isReady
        if (!wantBot && !wantSaved) {
            return@withContext Result.failure(
                IllegalStateException("Selected Telegram destination is still connecting. Open Cloud tab to check status.")
            )
        }

        val pendingFiles = dao.getAllFilesOnce().filter { file ->
            !file.isVault &&
                !file.isTrashed &&
                ((wantBot && file.telegramFileId.isNullOrBlank()) || (wantSaved && file.savedMessageId == null)) &&
                Formatters.classifyMime(file.mimeType, file.name) in setOf(
                    com.example.ui.utils.FileCategory.IMAGE,
                    com.example.ui.utils.FileCategory.VIDEO
                )
        }.sortedByDescending { it.createdAt }

        if (pendingFiles.isEmpty()) {
            return@withContext Result.success(0 to 0)
        }

        var succeeded = 0
        var failed = 0
        pendingFiles.forEachIndexed { idx, file ->
            onProgress(idx, pendingFiles.size, file.name)
            val taskId = UUID.randomUUID().toString()
            var chunks = dao.getChunksForFile(file.id).sortedBy { it.chunkIndex }

            // Fallback: if chunk rows were missing but local part_000.bin exists on disk, rebuild it
            if (chunks.isEmpty()) {
                val fallbackFile = File(chunksRootDir, "${file.id}/part_000.bin")
                if (fallbackFile.exists() && fallbackFile.length() > 0L) {
                    val rebuilt = ChunkEntity(
                        id = UUID.randomUUID().toString(),
                        fileId = file.id,
                        chunkIndex = 0,
                        sizeBytes = fallbackFile.length(),
                        localPath = fallbackFile.absolutePath,
                        sha256 = computeFileSha256(fallbackFile),
                        isEncrypted = false
                    )
                    dao.upsertChunks(listOf(rebuilt))
                    chunks = listOf(rebuilt)
                }
            }

            val totalBytes = file.sizeBytes.coerceAtLeast(1L)

            addOrUpdateTask(
                TransferTask(
                    id = taskId,
                    fileName = file.name,
                    direction = TransferDirection.UPLOAD,
                    status = TransferStatus.RUNNING,
                    totalBytes = totalBytes,
                    processedBytes = 0L,
                    currentChunk = 1,
                    totalChunks = chunks.size.coerceAtLeast(1),
                    modeLabel = "Backup All",
                    detailMessage = "Uploading to Telegram..."
                )
            )

            val customBaseUrl = settings.customBotApiUrl.ifBlank { null }
            val maxTgUploadBytes = TelegramBotClient.maxChunkBytes(customBaseUrl)
            var thumbTgId = file.thumbnailTelegramFileId
            var thumbLocalPath = file.thumbnailLocalPath
            var firstTgId: String? = file.telegramFileId
            var firstMsgId: Long? = file.telegramMessageId
            var firstSavedMsgId: Long? = file.savedMessageId
            var firstSavedRemoteId: String? = file.savedRemoteFileId
            var firstSavedTdId: Int? = file.savedTdFileId
            var allOk = chunks.isNotEmpty()
            var lastError: String? = null
            var uploadedBytes = 0L
            val updatedChunks = mutableListOf<ChunkEntity>()

            for ((cIdx, chunk) in chunks.withIndex()) {
                val needBot = wantBot && chunk.telegramFileId.isNullOrBlank()
                val needSaved = wantSaved && chunk.savedMessageId == null
                if (!needBot && !needSaved) {
                    if (firstTgId == null) {
                        firstTgId = chunk.telegramFileId
                        firstMsgId = chunk.telegramMessageId
                    }
                    if (firstSavedMsgId == null) {
                        firstSavedMsgId = chunk.savedMessageId
                        firstSavedRemoteId = chunk.savedRemoteFileId
                        firstSavedTdId = chunk.savedTdFileId
                    }
                    updatedChunks += chunk.copy(uploadStatus = "COMPLETED", lastError = null)
                    uploadedBytes += chunk.sizeBytes
                    continue
                }

                val localFile = resolveOrRecoverChunkFile(file, chunk, settings)

                if (localFile == null) {
                    allOk = false
                    lastError = "Local file copy missing on device (re-import this photo)"
                    updatedChunks += chunk.copy(uploadStatus = "FAILED", lastError = lastError)
                    continue
                }

                val netErr = checkNetworkAllowance(settings, localFile.length())
                if (netErr != null) {
                    allOk = false
                    lastError = netErr
                    updatedChunks += chunk.copy(uploadStatus = "PENDING", lastError = netErr)
                    continue
                }

                // Generate small thumbnail once for images if missing (original bytes stay untouched)
                if (cIdx == 0 && thumbLocalPath.isNullOrBlank() && file.mimeType.startsWith("image/", ignoreCase = true)) {
                    val thumbDest = File(thumbsRootDir, "${file.id}_thumb.jpg")
                    TelegramBotClient.generateThumbnailFile(localFile, thumbDest)?.let {
                        thumbLocalPath = it.absolutePath
                    }
                }

                dao.updateChunkUploadState(chunk.id, "UPLOADING", chunk.retryCount, null, chunk.telegramFileId, chunk.telegramMessageId)

                // Enforce 19 MB max chunk size on standard Telegram Bot API (larger only with custom endpoint)
                if (needBot && localFile.length() > maxTgUploadBytes) {
                    val splitSize = minOf(19L * 1024L * 1024L, maxTgUploadBytes)
                    var partIdx = 0
                    var splitOk = true
                    var partUploadedBytes = 0L
                    var retriesUsed = chunk.retryCount
                    val buf = ByteArray(64 * 1024)
                    val tempDir = File(chunksRootDir, "${file.id}/resplit").apply { mkdirs() }
                    FileInputStream(localFile).use { input ->
                        while (true) {
                            val tempPart = File(tempDir, "p_%03d.bin".format(partIdx))
                            var written = 0L
                            var eof = false
                            FileOutputStream(tempPart).use { out ->
                                while (written < splitSize) {
                                    val toRead = minOf(buf.size.toLong(), splitSize - written).toInt()
                                    val n = input.read(buf, 0, toRead)
                                    if (n <= 0) {
                                        eof = true
                                        break
                                    }
                                    out.write(buf, 0, n)
                                    written += n
                                }
                            }
                            if (written <= 0L) {
                                tempPart.delete()
                                break
                            }
                            val resPart = sendDocumentWithRetry(
                                botToken = settings.telegramBotToken,
                                chatId = settings.telegramChatId,
                                file = tempPart,
                                uploadFileName = "${file.name}.part%03d".format(partIdx),
                                caption = "Telefy Photos Backup • ${file.name} (${partIdx + 1})",
                                baseUrl = customBaseUrl,
                                onAttemptFailed = { attempt, err, _ ->
                                    retriesUsed = attempt
                                    dao.updateChunkUploadState(chunk.id, "UPLOADING", retriesUsed, err, firstTgId, firstMsgId)
                                }
                            )
                            tempPart.delete()
                            if (resPart.ok && !resPart.fileId.isNullOrBlank()) {
                                recordUploadDataIfMetered(written)
                                if (firstTgId == null) {
                                    firstTgId = resPart.fileId
                                    firstMsgId = resPart.messageId
                                }
                            } else {
                                splitOk = false
                                lastError = resPart.error ?: "Telegram rejected large file part"
                                break
                            }
                            partUploadedBytes += written
                            partIdx++
                            updateTask(taskId) {
                                it.copy(
                                    processedBytes = (uploadedBytes + partUploadedBytes).coerceAtMost(totalBytes),
                                    detailMessage = "Uploading part $partIdx..."
                                )
                            }
                            if (eof) break
                        }
                    }
                    tempDir.deleteRecursively()
                    var savedMsgIdSplit = chunk.savedMessageId
                    var savedRemoteIdSplit = chunk.savedRemoteFileId
                    var savedTdIdSplit = chunk.savedTdFileId
                    if (needSaved) {
                        val savedRes = accountClient.uploadFileToSavedMessages(
                            file = localFile,
                            fileName = file.name,
                            mimeType = file.mimeType,
                            caption = "Telefy Backup • ${file.name}",
                            isEncrypted = file.isEncrypted
                        )
                        if (savedRes.ok && savedRes.messageId != null) {
                            savedMsgIdSplit = savedRes.messageId
                            savedRemoteIdSplit = savedRes.remoteFileId
                            savedTdIdSplit = savedRes.tdFileId
                            if (firstSavedMsgId == null) {
                                firstSavedMsgId = savedRes.messageId
                                firstSavedRemoteId = savedRes.remoteFileId
                                firstSavedTdId = savedRes.tdFileId
                            }
                        } else {
                            splitOk = false
                            lastError = savedRes.error ?: "Saved Messages upload failed"
                        }
                    }
                    if (!splitOk) allOk = false
                    val statusStr = if (splitOk && (firstTgId != null || savedMsgIdSplit != null)) "COMPLETED" else "FAILED"
                    val updated = chunk.copy(
                        telegramFileId = firstTgId ?: chunk.telegramFileId,
                        telegramMessageId = firstMsgId ?: chunk.telegramMessageId,
                        savedMessageId = savedMsgIdSplit,
                        savedRemoteFileId = savedRemoteIdSplit,
                        savedTdFileId = savedTdIdSplit,
                        uploadStatus = statusStr,
                        retryCount = retriesUsed,
                        lastError = if (splitOk) null else lastError
                    )
                    dao.upsertChunks(listOf(updated))
                    updatedChunks += updated
                    uploadedBytes += localFile.length()
                    continue
                }

                var retriesUsed = chunk.retryCount
                val uploadName = if (chunks.size > 1) "${file.name}.part%03d".format(chunk.chunkIndex) else file.name
                val res = if (needBot) {
                    sendDocumentWithRetry(
                        botToken = settings.telegramBotToken,
                        chatId = settings.telegramChatId,
                        file = localFile,
                        uploadFileName = uploadName,
                        caption = "Telefy Photos Backup • ${file.name}",
                        baseUrl = customBaseUrl,
                        onAttemptFailed = { attempt, err, waitSec ->
                            retriesUsed = attempt
                            val errMsg = if (waitSec > 0) "$err (retry in ${waitSec}s)" else err
                            dao.updateChunkUploadState(chunk.id, "UPLOADING", retriesUsed, errMsg, null, null)
                            updateTask(taskId) {
                                it.copy(detailMessage = "Chunk ${cIdx + 1} retry #$attempt (${waitSec}s wait)...")
                            }
                        }
                    )
                } else {
                    com.example.data.telegram.TelegramUploadResult(ok = false)
                }

                var savedMsgId = chunk.savedMessageId
                var savedRemoteId = chunk.savedRemoteFileId
                var savedTdId = chunk.savedTdFileId
                var chunkSavedOk = !wantSaved || savedMsgId != null
                if (wantSaved && savedMsgId == null) {
                    val savedRes = accountClient.uploadFileToSavedMessages(
                        file = localFile,
                        fileName = uploadName,
                        mimeType = file.mimeType,
                        caption = "Telefy Backup • ${file.name}",
                        isEncrypted = file.isEncrypted
                    )
                    if (savedRes.ok && savedRes.messageId != null) {
                        savedMsgId = savedRes.messageId
                        savedRemoteId = savedRes.remoteFileId
                        savedTdId = savedRes.tdFileId
                        chunkSavedOk = true
                        recordUploadDataIfMetered(localFile.length())
                        if (firstSavedMsgId == null) {
                            firstSavedMsgId = savedRes.messageId
                            firstSavedRemoteId = savedRes.remoteFileId
                            firstSavedTdId = savedRes.tdFileId
                        }
                    } else {
                        allOk = false
                        chunkSavedOk = false
                        lastError = savedRes.error ?: "Saved Messages upload failed"
                    }
                }

                val chunkBotOk = !wantBot || (res.ok && !res.fileId.isNullOrBlank())
                val updatedChunk = if (chunkBotOk && chunkSavedOk) {
                    if (wantBot && res.ok && !res.fileId.isNullOrBlank()) {
                        recordUploadDataIfMetered(localFile.length())
                        if (firstTgId == null) {
                            firstTgId = res.fileId
                            firstMsgId = res.messageId
                        }
                    }
                    chunk.copy(
                        telegramFileId = if (res.ok) res.fileId ?: chunk.telegramFileId else chunk.telegramFileId,
                        telegramMessageId = if (res.ok) res.messageId ?: chunk.telegramMessageId else chunk.telegramMessageId,
                        savedMessageId = savedMsgId,
                        savedRemoteFileId = savedRemoteId,
                        savedTdFileId = savedTdId,
                        uploadStatus = "COMPLETED",
                        retryCount = retriesUsed,
                        lastError = null
                    )
                } else {
                    allOk = false
                    lastError = lastError ?: res.error ?: "Telegram upload rejected"
                    chunk.copy(
                        telegramFileId = if (res.ok) res.fileId ?: chunk.telegramFileId else chunk.telegramFileId,
                        telegramMessageId = if (res.ok) res.messageId ?: chunk.telegramMessageId else chunk.telegramMessageId,
                        savedMessageId = savedMsgId,
                        savedRemoteFileId = savedRemoteId,
                        savedTdFileId = savedTdId,
                        uploadStatus = "FAILED",
                        retryCount = retriesUsed,
                        lastError = lastError
                    )
                }
                dao.upsertChunks(listOf(updatedChunk))
                updatedChunks += updatedChunk
                uploadedBytes += localFile.length()
                updateTask(taskId) {
                    it.copy(
                        currentChunk = cIdx + 1,
                        processedBytes = uploadedBytes.coerceAtMost(totalBytes),
                        detailMessage = "Chunk ${cIdx + 1}/${chunks.size}"
                    )
                }
            }

            // Upload thumbnail separately for images so future restores show previews immediately
            if (wantBot && thumbTgId.isNullOrBlank() && !thumbLocalPath.isNullOrBlank()) {
                val thumbFile = File(thumbLocalPath!!)
                if (thumbFile.exists() && thumbFile.length() > 0L) {
                    val tRes = sendDocumentWithRetry(
                        botToken = settings.telegramBotToken,
                        chatId = settings.telegramChatId,
                        file = thumbFile,
                        uploadFileName = "thumb_${file.id.take(8)}.jpg",
                        caption = "Telefy Thumbnail • ${file.name}",
                        baseUrl = customBaseUrl,
                        maxAttempts = 2
                    )
                    if (tRes.ok && !tRes.fileId.isNullOrBlank()) {
                        thumbTgId = tRes.fileId
                        recordUploadDataIfMetered(thumbFile.length())
                    }
                }
            }

            if (updatedChunks.isNotEmpty()) dao.upsertChunks(updatedChunks)
            val anyUploaded = firstTgId != null || firstSavedMsgId != null
            if (anyUploaded) {
                val mode = when {
                    firstTgId != null && firstSavedMsgId != null -> "TELEGRAM_BOTH"
                    firstSavedMsgId != null -> "TELEGRAM_SAVED_MESSAGES"
                    else -> "TELEGRAM_SYNCED"
                }
                dao.upsertFile(
                    file.copy(
                        telegramFileId = firstTgId,
                        telegramMessageId = firstMsgId,
                        savedMessageId = firstSavedMsgId,
                        savedRemoteFileId = firstSavedRemoteId,
                        savedTdFileId = firstSavedTdId,
                        thumbnailLocalPath = thumbLocalPath,
                        thumbnailTelegramFileId = thumbTgId,
                        isVerified = allOk,
                        storageMode = mode,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }

            if (allOk && anyUploaded) {
                succeeded++
                updateTask(taskId) {
                    it.copy(
                        status = TransferStatus.COMPLETED,
                        processedBytes = totalBytes,
                        detailMessage = "Backed up to ${settings.activeCloudSummary}"
                    )
                }
            } else {
                failed++
                updateTask(taskId) {
                    it.copy(
                        status = TransferStatus.FAILED,
                        detailMessage = "Backup failed",
                        errorMessage = lastError ?: "Could not upload all chunks"
                    )
                }
                log(
                    action = "Backup Failed",
                    detail = "${file.name}: ${lastError ?: "Unknown error"}",
                    level = "WARN",
                    fileId = file.id
                )
            }
        }

        onProgress(pendingFiles.size, pendingFiles.size, "")
        log(
            action = "Backup All Finished",
            detail = "$succeeded backed up, $failed failed out of ${pendingFiles.size} photo(s)/video(s).",
            level = if (failed == 0) "SUCCESS" else "WARN"
        )
        Result.success(succeeded to failed)
    }
    suspend fun setViewMode(mode: String) = prefs.setViewMode(mode)
    suspend fun setSort(sortBy: String, sortAsc: Boolean) = prefs.setSort(sortBy, sortAsc)
    suspend fun setVaultAutoLockSeconds(seconds: Int) = prefs.setVaultAutoLockSeconds(seconds)

    suspend fun setupVaultPassphrase(passphrase: String): SecretKey = withContext(Dispatchers.Default) {
        val salt = VaultCryptoManager.generateSaltBase64()
        val hash = VaultCryptoManager.hashPassphraseForVerification(passphrase, salt)
        prefs.setVaultCredentials(hash, salt)
        log("Private Vault Initialized", "AES-256-GCM key & PBKDF2 verifier created.", "SUCCESS")
        VaultCryptoManager.deriveAesKey(passphrase, salt)
    }

    suspend fun unlockVault(passphrase: String): SecretKey? = withContext(Dispatchers.Default) {
        val settings = prefs.settingsFlow.first()
        val salt = settings.vaultPinSalt ?: return@withContext null
        val hash = settings.vaultPinHash ?: return@withContext null
        val key = VaultCryptoManager.verifyPassphrase(passphrase, salt, hash)
        if (key != null) {
            log("Vault Unlocked", "AES-256 session active.", "INFO")
        } else {
            log("Vault Unlock Failed", "Invalid PIN/Passphrase attempt.", "WARN")
        }
        key
    }

    fun decryptVaultFileMetadata(file: FileEntity, key: SecretKey): Pair<String, String> {
        return try {
            val cipher = file.encryptedMeta ?: return file.name to file.mimeType
            val iv = file.encryptedMetaIv ?: return file.name to file.mimeType
            val json = JSONObject(VaultCryptoManager.decryptString(cipher, iv, key))
            json.optString("name", file.name) to json.optString("mimeType", file.mimeType)
        } catch (_: Exception) {
            file.name to file.mimeType
        }
    }

    fun cancelTransfer(taskId: String) {
        cancelledTaskIds.add(taskId)
    }

    fun clearCompletedTransfers() {
        _transfers.update { list ->
            list.filter { it.status == TransferStatus.QUEUED || it.status == TransferStatus.RUNNING }
        }
    }

    suspend fun clearActivityLogs() = dao.clearLogs()

    private fun addOrUpdateTask(task: TransferTask) {
        _transfers.update { current -> listOf(task) + current }
    }

    private fun updateTask(taskId: String, transform: (TransferTask) -> TransferTask) {
        _transfers.update { list ->
            list.map { if (it.id == taskId) transform(it) else it }
        }
    }

    suspend fun log(action: String, detail: String, level: String = "INFO", fileId: String? = null) {
        dao.insertLog(
            ActivityLogEntity(
                timestamp = System.currentTimeMillis(),
                action = action,
                detail = detail,
                level = level,
                fileId = fileId
            )
        )
    }
}
