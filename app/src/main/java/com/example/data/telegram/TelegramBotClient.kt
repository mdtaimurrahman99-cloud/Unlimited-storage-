package com.example.data.telegram

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class TelegramConnectionResult(
    val ok: Boolean,
    val botUsername: String? = null,
    val chatTitle: String? = null,
    val message: String
)

data class TelegramUploadResult(
    val ok: Boolean,
    val fileId: String? = null,
    val messageId: Long? = null,
    val error: String? = null,
    val retryAfterSeconds: Long? = null,
    val httpCode: Int = 0
)

data class TelegramPinnedDocumentResult(
    val ok: Boolean,
    val fileId: String? = null,
    val fileName: String? = null,
    val messageId: Long? = null,
    val contentText: String? = null,
    val error: String? = null
)

data class TelegramPinResult(
    val ok: Boolean,
    val error: String? = null,
    val errorCode: Int = 0
)

data class TelegramMediaPost(
    val updateId: Long,
    val messageId: Long,
    val chatId: Long,
    val dateSeconds: Long,
    val fileId: String,
    val fileUniqueId: String?,
    val fileName: String,
    val mimeType: String,
    val fileSize: Long,
    val caption: String,
    val isForwardedFromChannel: Boolean = false
)

data class TelegramSyncFetchResult(
    val ok: Boolean,
    val posts: List<TelegramMediaPost> = emptyList(),
    val highestUpdateId: Long = 0L,
    val matchedChatTitle: String? = null,
    val error: String? = null
)

class TelegramBotClient(
    private val defaultBaseUrl: String = STANDARD_BASE_URL,
    private val client: OkHttpClient = defaultOkHttpClient(),
    private val delayFn: suspend (Long) -> Unit = { delay(it) }
) {
    companion object {
        const val STANDARD_BASE_URL = "https://api.telegram.org"

        /** Standard Bot API download limit is 20 MB; cap chunks at 19 MB for reliable restore. */
        const val STANDARD_MAX_CHUNK_BYTES = 19L * 1024L * 1024L

        /** Custom self-hosted Bot API servers support much larger files (up to 2 GB). */
        const val CUSTOM_MAX_CHUNK_BYTES = 200L * 1024L * 1024L

        fun isCustomEndpoint(customBaseUrl: String?): Boolean {
            val cleaned = customBaseUrl?.trim().orEmpty().trimEnd('/')
            return cleaned.isNotEmpty() && !cleaned.equals(STANDARD_BASE_URL, ignoreCase = true)
        }

        fun maxChunkBytes(customBaseUrl: String?): Long =
            if (isCustomEndpoint(customBaseUrl)) CUSTOM_MAX_CHUNK_BYTES else STANDARD_MAX_CHUNK_BYTES

        fun clampChunkBytes(requestedBytes: Long, customBaseUrl: String?): Long {
            val max = maxChunkBytes(customBaseUrl)
            return requestedBytes.coerceIn(1L * 1024L * 1024L, max)
        }

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .build()

        /**
         * Generates a small JPEG thumbnail (max dimension 320px) for fast gallery restore previews.
         * Leaves the original file completely untouched.
         */
        fun generateThumbnailFile(sourceFile: File, destFile: File, maxDimensionPx: Int = 320): File? {
            return try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

                var sample = 1
                while (bounds.outWidth / sample > maxDimensionPx * 2 || bounds.outHeight / sample > maxDimensionPx * 2) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts) ?: return null

                val scale = minOf(
                    1f,
                    maxDimensionPx.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
                )
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                        if (it != decoded) decoded.recycle()
                    }
                } else decoded

                destFile.parentFile?.mkdirs()
                FileOutputStream(destFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 76, out)
                }
                scaled.recycle()
                destFile.takeIf { it.exists() && it.length() > 0L }
            } catch (_: Exception) {
                null
            }
        }

        /**
         * Extracts a JPEG preview frame from a video file (max dimension 320px) using
         * OPTION_CLOSEST_SYNC for fast, low-memory thumbnail generation.
         */
        fun generateVideoThumbnailFile(
            videoFile: File,
            destFile: File,
            maxDimensionPx: Int = 320
        ): File? {
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(videoFile.absolutePath)
                val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: return null
                val scale = minOf(
                    1f,
                    maxDimensionPx.toFloat() / maxOf(frame.width, frame.height).coerceAtLeast(1).toFloat()
                )
                val targetW = (frame.width * scale).toInt().coerceAtLeast(1)
                val targetH = (frame.height * scale).toInt().coerceAtLeast(1)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(frame, targetW, targetH, true).also {
                        if (it != frame) frame.recycle()
                    }
                } else frame

                destFile.parentFile?.mkdirs()
                FileOutputStream(destFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 76, out)
                }
                scaled.recycle()
                destFile.takeIf { it.exists() && it.length() > 0L }
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

        /**
         * Extracts basic video dimensions and duration in seconds for Telegram `sendVideo` streaming metadata.
         */
        fun extractVideoMetadata(videoFile: File): Triple<Int, Int, Int>? {
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(videoFile.absolutePath)
                val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val (w, h) = if (rotation == 90 || rotation == 270) height to width else width to height
                Triple(w.coerceAtLeast(0), h.coerceAtLeast(0), (durationMs / 1000L).toInt().coerceAtLeast(0))
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    private fun resolveBaseUrl(baseUrlOverride: String?): String {
        val raw = baseUrlOverride?.trim().orEmpty().ifBlank { defaultBaseUrl }
        return raw.trimEnd('/')
    }

    suspend fun testConnection(
        botToken: String,
        chatId: String,
        baseUrl: String? = null
    ): TelegramConnectionResult = withContext(Dispatchers.IO) {
        if (botToken.isBlank() || chatId.isBlank()) {
            return@withContext TelegramConnectionResult(
                ok = false,
                message = "Bot Token and Chat/Channel ID are required."
            )
        }
        val root = resolveBaseUrl(baseUrl)
        try {
            val meReq = Request.Builder()
                .url("$root/bot${botToken.trim()}/getMe")
                .get()
                .build()
            val meBody = client.newCall(meReq).execute().use { resp ->
                resp.body?.string().orEmpty()
            }
            val meJson = JSONObject(meBody)
            if (!meJson.optBoolean("ok", false)) {
                val desc = meJson.optString("description", "Invalid bot token")
                return@withContext TelegramConnectionResult(false, message = "Bot check failed: $desc")
            }
            val botUsername = meJson.getJSONObject("result").optString("username", "unknown_bot")

            val encodedChat = URLEncoder.encode(chatId.trim(), "UTF-8")
            val chatReq = Request.Builder()
                .url("$root/bot${botToken.trim()}/getChat?chat_id=$encodedChat")
                .get()
                .build()
            val chatBody = client.newCall(chatReq).execute().use { resp ->
                resp.body?.string().orEmpty()
            }
            val chatJson = JSONObject(chatBody)
            if (!chatJson.optBoolean("ok", false)) {
                val desc = chatJson.optString("description", "Chat unreachable")
                return@withContext TelegramConnectionResult(
                    ok = false,
                    botUsername = "@$botUsername",
                    message = "Bot @$botUsername OK, but chat failed: $desc"
                )
            }
            val chatObj = chatJson.getJSONObject("result")
            val chatTitle = chatObj.optString("title")
                .ifBlank { chatObj.optString("username") }
                .ifBlank { chatId }

            TelegramConnectionResult(
                ok = true,
                botUsername = "@$botUsername",
                chatTitle = chatTitle,
                message = "Connected to @$botUsername -> $chatTitle"
            )
        } catch (e: Exception) {
            TelegramConnectionResult(
                ok = false,
                message = "Network error: ${e.localizedMessage ?: "Unable to reach $root"}"
            )
        }
    }

    suspend fun sendDocument(
        botToken: String,
        chatId: String,
        file: File,
        uploadFileName: String,
        caption: String? = null,
        baseUrl: String? = null,
        onProgress: (written: Long, total: Long) -> Unit = { _, _ -> }
    ): TelegramUploadResult = withContext(Dispatchers.IO) {
        val root = resolveBaseUrl(baseUrl)
        try {
            val fileBody = ProgressFileRequestBody(file, onProgress)
            val multipartBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId.trim())
                .addFormDataPart("document", uploadFileName, fileBody)
            if (!caption.isNullOrBlank()) {
                multipartBuilder.addFormDataPart("caption", caption.take(1024))
            }

            val req = Request.Builder()
                .url("$root/bot${botToken.trim()}/sendDocument")
                .post(multipartBuilder.build())
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val httpCode = resp.code
                if (raw.isBlank()) {
                    val headerRetry = resp.header("Retry-After")?.toLongOrNull()
                    return@withContext TelegramUploadResult(
                        ok = false,
                        error = "HTTP $httpCode",
                        retryAfterSeconds = headerRetry,
                        httpCode = httpCode
                    )
                }
                val json = JSONObject(raw)
                if (!json.optBoolean("ok", false)) {
                    val paramRetry = json.optJSONObject("parameters")?.optLong("retry_after", -1L)
                        ?.takeIf { it > 0L }
                    val headerRetry = resp.header("Retry-After")?.toLongOrNull()?.takeIf { it > 0L }
                    val desc = json.optString("description", "Telegram upload rejected")
                    val regexRetry = Regex("retry after (\\d+)", RegexOption.IGNORE_CASE)
                        .find(desc)?.groupValues?.getOrNull(1)?.toLongOrNull()
                    return@withContext TelegramUploadResult(
                        ok = false,
                        error = desc,
                        retryAfterSeconds = paramRetry ?: headerRetry ?: regexRetry,
                        httpCode = httpCode
                    )
                }
                val result = json.getJSONObject("result")
                val messageId = result.optLong("message_id", -1L).takeIf { it > 0 }
                val docId = result.optJSONObject("document")?.optString("file_id")
                    ?: result.optJSONObject("video")?.optString("file_id")
                    ?: result.optJSONObject("audio")?.optString("file_id")
                    ?: result.optJSONArray("photo")?.let { arr ->
                        if (arr.length() > 0) arr.getJSONObject(arr.length() - 1).optString("file_id") else null
                    }
                TelegramUploadResult(
                    ok = !docId.isNullOrBlank(),
                    fileId = docId,
                    messageId = messageId,
                    error = if (docId.isNullOrBlank()) "Missing file_id in Telegram response" else null,
                    httpCode = httpCode
                )
            }
        } catch (e: Exception) {
            TelegramUploadResult(
                ok = false,
                error = e.localizedMessage ?: "Telegram upload failed"
            )
        }
    }

    /**
     * Uploads a document with automatic HTTP 429 / retry_after honoring and per-attempt callbacks
     * so callers (Repository / Worker) can persist retryCount & lastError in Room.
     */
    suspend fun sendDocumentWithRetry(
        botToken: String,
        chatId: String,
        file: File,
        uploadFileName: String,
        caption: String? = null,
        baseUrl: String? = null,
        maxAttempts: Int = 4,
        onAttemptFailed: suspend (attempt: Int, error: String, waitSeconds: Long) -> Unit = { _, _, _ -> },
        onProgress: (written: Long, total: Long) -> Unit = { _, _ -> }
    ): TelegramUploadResult {
        var lastResult = TelegramUploadResult(false, error = "Upload not started")
        repeat(maxAttempts) { idx ->
            val attempt = idx + 1
            val res = sendDocument(
                botToken = botToken,
                chatId = chatId,
                file = file,
                uploadFileName = uploadFileName,
                caption = caption,
                baseUrl = baseUrl,
                onProgress = onProgress
            )
            lastResult = res
            if (res.ok && !res.fileId.isNullOrBlank()) return res

            if (attempt < maxAttempts) {
                val waitSec = when {
                    res.httpCode == 429 || res.retryAfterSeconds != null ->
                        (res.retryAfterSeconds ?: 5L).coerceAtLeast(1L)
                    else -> (attempt * 2L).coerceAtMost(30L)
                }
                onAttemptFailed(attempt, res.error ?: "HTTP ${res.httpCode}", waitSec)
                delayFn(waitSec * 1000L)
            } else {
                onAttemptFailed(attempt, res.error ?: "HTTP ${res.httpCode}", 0L)
            }
        }
        return lastResult
    }

    /**
     * Uploads a single non-encrypted video via Telegram Bot API `sendVideo` with
     * `supports_streaming = true` so videos stream directly inside Telegram and Telefy.
     */
    suspend fun sendVideo(
        botToken: String,
        chatId: String,
        file: File,
        uploadFileName: String,
        mimeType: String = "video/mp4",
        caption: String? = null,
        thumbnailFile: File? = null,
        width: Int = 0,
        height: Int = 0,
        durationSeconds: Int = 0,
        baseUrl: String? = null,
        onProgress: (written: Long, total: Long) -> Unit = { _, _ -> }
    ): TelegramUploadResult = withContext(Dispatchers.IO) {
        val root = resolveBaseUrl(baseUrl)
        try {
            val fileBody = ProgressFileRequestBody(file, onProgress, contentMimeType = mimeType)
            val multipartBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId.trim())
                .addFormDataPart("supports_streaming", "true")
                .addFormDataPart("video", uploadFileName, fileBody)
            if (width > 0) multipartBuilder.addFormDataPart("width", width.toString())
            if (height > 0) multipartBuilder.addFormDataPart("height", height.toString())
            if (durationSeconds > 0) multipartBuilder.addFormDataPart("duration", durationSeconds.toString())
            if (!caption.isNullOrBlank()) {
                multipartBuilder.addFormDataPart("caption", caption.take(1024))
            }
            if (thumbnailFile != null && thumbnailFile.exists() && thumbnailFile.length() > 0L) {
                multipartBuilder.addFormDataPart(
                    "thumbnail",
                    "thumb.jpg",
                    ProgressFileRequestBody(thumbnailFile, { _, _ -> }, contentMimeType = "image/jpeg")
                )
            }

            val req = Request.Builder()
                .url("$root/bot${botToken.trim()}/sendVideo")
                .post(multipartBuilder.build())
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val httpCode = resp.code
                if (raw.isBlank()) {
                    val headerRetry = resp.header("Retry-After")?.toLongOrNull()
                    return@withContext TelegramUploadResult(
                        ok = false,
                        error = "HTTP $httpCode",
                        retryAfterSeconds = headerRetry,
                        httpCode = httpCode
                    )
                }
                val json = JSONObject(raw)
                if (!json.optBoolean("ok", false)) {
                    val paramRetry = json.optJSONObject("parameters")?.optLong("retry_after", -1L)
                        ?.takeIf { it > 0L }
                    val headerRetry = resp.header("Retry-After")?.toLongOrNull()?.takeIf { it > 0L }
                    val desc = json.optString("description", "Telegram video upload rejected")
                    val regexRetry = Regex("retry after (\\d+)", RegexOption.IGNORE_CASE)
                        .find(desc)?.groupValues?.getOrNull(1)?.toLongOrNull()
                    return@withContext TelegramUploadResult(
                        ok = false,
                        error = desc,
                        retryAfterSeconds = paramRetry ?: headerRetry ?: regexRetry,
                        httpCode = httpCode
                    )
                }
                val result = json.getJSONObject("result")
                val messageId = result.optLong("message_id", -1L).takeIf { it > 0 }
                val fileId = result.optJSONObject("video")?.optString("file_id")
                    ?: result.optJSONObject("document")?.optString("file_id")
                TelegramUploadResult(
                    ok = !fileId.isNullOrBlank(),
                    fileId = fileId,
                    messageId = messageId,
                    error = if (fileId.isNullOrBlank()) "Missing file_id in Telegram video response" else null,
                    httpCode = httpCode
                )
            }
        } catch (e: Exception) {
            TelegramUploadResult(
                ok = false,
                error = e.localizedMessage ?: "Telegram video upload failed"
            )
        }
    }

    /**
     * Tries `sendVideo` first for native streaming playback; on non-rate-limit rejection
     * falls back automatically to `sendDocumentWithRetry` so uploads never stall.
     */
    suspend fun sendVideoWithFallback(
        botToken: String,
        chatId: String,
        file: File,
        uploadFileName: String,
        mimeType: String = "video/mp4",
        caption: String? = null,
        thumbnailFile: File? = null,
        width: Int = 0,
        height: Int = 0,
        durationSeconds: Int = 0,
        baseUrl: String? = null,
        onAttemptFailed: suspend (attempt: Int, error: String, waitSeconds: Long) -> Unit = { _, _, _ -> },
        onProgress: (written: Long, total: Long) -> Unit = { _, _ -> }
    ): TelegramUploadResult {
        val videoRes = sendVideo(
            botToken = botToken,
            chatId = chatId,
            file = file,
            uploadFileName = uploadFileName,
            mimeType = mimeType,
            caption = caption,
            thumbnailFile = thumbnailFile,
            width = width,
            height = height,
            durationSeconds = durationSeconds,
            baseUrl = baseUrl,
            onProgress = onProgress
        )
        if (videoRes.ok && !videoRes.fileId.isNullOrBlank()) return videoRes

        // Fall back smoothly to sendDocumentWithRetry so unusual containers (e.g. MKV/AVI) still upload cleanly.
        onAttemptFailed(1, videoRes.error ?: "sendVideo fallback", 0L)
        return sendDocumentWithRetry(
            botToken = botToken,
            chatId = chatId,
            file = file,
            uploadFileName = uploadFileName,
            caption = caption,
            baseUrl = baseUrl,
            maxAttempts = 3,
            onAttemptFailed = onAttemptFailed,
            onProgress = onProgress
        )
    }

    suspend fun pinChatMessageDetailed(
        botToken: String,
        chatId: String,
        messageId: Long,
        baseUrl: String? = null
    ): TelegramPinResult = withContext(Dispatchers.IO) {
        val root = resolveBaseUrl(baseUrl)
        try {
            val cleanChatId = chatId.trim()
            val form = FormBody.Builder()
                .add("chat_id", cleanChatId)
                .add("message_id", messageId.toString())
                .add("disable_notification", "true")
                .build()
            val req = Request.Builder()
                .url("$root/bot${botToken.trim()}/pinChatMessage")
                .post(form)
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) {
                    return@withContext TelegramPinResult(
                        ok = false,
                        error = "HTTP ${resp.code} with empty response",
                        errorCode = resp.code
                    )
                }
                val json = JSONObject(raw)
                val ok = json.optBoolean("ok", false)
                if (ok) {
                    TelegramPinResult(ok = true)
                } else {
                    TelegramPinResult(
                        ok = false,
                        error = json.optString("description", "Telegram rejected pin request"),
                        errorCode = json.optInt("error_code", resp.code)
                    )
                }
            }
        } catch (e: Exception) {
            TelegramPinResult(
                ok = false,
                error = e.localizedMessage ?: "Network error while pinning message"
            )
        }
    }

    suspend fun pinChatMessage(
        botToken: String,
        chatId: String,
        messageId: Long,
        baseUrl: String? = null
    ): Boolean = pinChatMessageDetailed(botToken, chatId, messageId, baseUrl).ok

    /**
     * Reads `getChat` -> `pinned_message.document` and downloads its raw text content
     * (used on fresh installs to restore the daily encrypted Room index).
     */
    suspend fun fetchPinnedIndexDocument(
        botToken: String,
        chatId: String,
        tempDir: File,
        baseUrl: String? = null
    ): TelegramPinnedDocumentResult = withContext(Dispatchers.IO) {
        val root = resolveBaseUrl(baseUrl)
        val dest = File(tempDir.apply { mkdirs() }, "pinned_restore_${System.currentTimeMillis()}.json")
        try {
            val encodedChat = URLEncoder.encode(chatId.trim(), "UTF-8")
            val chatReq = Request.Builder()
                .url("$root/bot${botToken.trim()}/getChat?chat_id=$encodedChat")
                .get()
                .build()
            val chatBody = client.newCall(chatReq).execute().use { it.body?.string().orEmpty() }
            if (chatBody.isBlank()) {
                return@withContext TelegramPinnedDocumentResult(
                    ok = false,
                    error = "Empty response from Telegram while checking channel."
                )
            }
            val chatJson = JSONObject(chatBody)
            if (!chatJson.optBoolean("ok", false)) {
                return@withContext TelegramPinnedDocumentResult(
                    ok = false,
                    error = chatJson.optString("description", "Unable to read channel info")
                )
            }
            val resultObj = chatJson.optJSONObject("result")
                ?: return@withContext TelegramPinnedDocumentResult(
                    ok = false,
                    error = "Invalid channel response from Telegram."
                )
            val pinned = resultObj.optJSONObject("pinned_message")
                ?: return@withContext TelegramPinnedDocumentResult(
                    ok = false,
                    error = "No pinned index backup found in Telegram channel."
                )
            val doc = pinned.optJSONObject("document")
                ?: return@withContext TelegramPinnedDocumentResult(
                    ok = false,
                    error = "Pinned message does not contain an index document."
                )
            val fileId = doc.optString("file_id")
            if (fileId.isBlank()) {
                return@withContext TelegramPinnedDocumentResult(
                    ok = false,
                    error = "Pinned index document is missing file_id."
                )
            }
            val fileName = doc.optString("file_name", "pinned_index.json")
            val msgId = pinned.optLong("message_id", -1L).takeIf { it > 0L }

            val ok = downloadFile(botToken, fileId, dest, baseUrl = baseUrl)
            if (!ok || !dest.exists() || dest.length() == 0L) {
                return@withContext TelegramPinnedDocumentResult(
                    ok = false,
                    error = "Failed to download pinned index file from Telegram."
                )
            }
            if (dest.length() > 16L * 1024L * 1024L) {
                return@withContext TelegramPinnedDocumentResult(
                    ok = false,
                    error = "Pinned index file is unexpectedly large (${dest.length() / (1024 * 1024)} MB)."
                )
            }
            val text = dest.readText(Charsets.UTF_8)
            TelegramPinnedDocumentResult(
                ok = true,
                fileId = fileId,
                fileName = fileName,
                messageId = msgId,
                contentText = text
            )
        } catch (e: Exception) {
            TelegramPinnedDocumentResult(
                ok = false,
                error = e.localizedMessage ?: "Failed to fetch pinned index"
            )
        } finally {
            runCatching { if (dest.exists()) dest.delete() }
        }
    }

    suspend fun downloadFile(
        botToken: String,
        telegramFileId: String,
        destination: File,
        baseUrl: String? = null,
        onProgress: (read: Long, total: Long) -> Unit = { _, _ -> }
    ): Boolean = withContext(Dispatchers.IO) {
        val root = resolveBaseUrl(baseUrl)
        try {
            val infoReq = Request.Builder()
                .url("$root/bot${botToken.trim()}/getFile?file_id=${URLEncoder.encode(telegramFileId, "UTF-8")}")
                .get()
                .build()
            val infoBody = client.newCall(infoReq).execute().use { it.body?.string().orEmpty() }
            val infoJson = JSONObject(infoBody)
            if (!infoJson.optBoolean("ok", false)) return@withContext false

            val filePath = infoJson.getJSONObject("result").optString("file_path")
            if (filePath.isBlank()) return@withContext false

            val dlReq = Request.Builder()
                .url("$root/file/bot${botToken.trim()}/$filePath")
                .get()
                .build()
            client.newCall(dlReq).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext false
                val body = resp.body ?: return@withContext false
                val total = body.contentLength()
                destination.parentFile?.mkdirs()
                body.byteStream().use { input ->
                    destination.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        var downloaded = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            downloaded += n
                            onProgress(downloaded, total)
                        }
                    }
                }
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchChannelMediaPosts(
        botToken: String,
        targetChatId: String,
        offset: Long = 0L,
        baseUrl: String? = null
    ): TelegramSyncFetchResult = withContext(Dispatchers.IO) {
        val cleanToken = botToken.trim()
        val cleanTarget = targetChatId.trim()
        val root = resolveBaseUrl(baseUrl)
        if (cleanToken.isBlank() || cleanTarget.isBlank()) {
            return@withContext TelegramSyncFetchResult(
                ok = false,
                error = "Bot Token and Channel ID are required."
            )
        }

        try {
            val encodedChat = URLEncoder.encode(cleanTarget, "UTF-8")
            var resolvedChatId: Long? = cleanTarget.toLongOrNull()
            var resolvedUsername: String? = if (cleanTarget.startsWith("@")) {
                cleanTarget.removePrefix("@").lowercase()
            } else null
            var resolvedTitle: String? = null

            val chatReq = Request.Builder()
                .url("$root/bot$cleanToken/getChat?chat_id=$encodedChat")
                .get()
                .build()
            client.newCall(chatReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (body.isNotBlank()) {
                    val chatJson = JSONObject(body)
                    if (chatJson.optBoolean("ok", false)) {
                        val chatObj = chatJson.getJSONObject("result")
                        resolvedChatId = chatObj.optLong("id", 0L).takeIf { it != 0L } ?: resolvedChatId
                        val uname = chatObj.optString("username").trim().lowercase()
                        if (uname.isNotBlank()) resolvedUsername = uname
                        resolvedTitle = chatObj.optString("title")
                            .ifBlank { chatObj.optString("username") }
                            .ifBlank { null }
                    }
                }
            }

            val allowedUpdates = URLEncoder.encode(
                "[\"channel_post\",\"edited_channel_post\",\"message\"]",
                "UTF-8"
            )
            val offsetParam = if (offset > 0L) "&offset=$offset" else ""
            val updatesUrl = "$root/bot$cleanToken/getUpdates?limit=100&timeout=0&allowed_updates=$allowedUpdates$offsetParam"

            val updatesReq = Request.Builder()
                .url(updatesUrl)
                .get()
                .build()
            val rawBody = client.newCall(updatesReq).execute().use { resp ->
                resp.body?.string().orEmpty()
            }
            if (rawBody.isBlank()) {
                return@withContext TelegramSyncFetchResult(ok = false, error = "Empty response from Telegram")
            }

            val rootJson = JSONObject(rawBody)
            if (!rootJson.optBoolean("ok", false)) {
                return@withContext TelegramSyncFetchResult(
                    ok = false,
                    error = rootJson.optString("description", "Failed to read Telegram updates")
                )
            }

            val results = rootJson.optJSONArray("result")
            if (results == null || results.length() == 0) {
                return@withContext TelegramSyncFetchResult(
                    ok = true,
                    posts = emptyList(),
                    highestUpdateId = offset,
                    matchedChatTitle = resolvedTitle
                )
            }

            var highestUpdate = offset
            val posts = mutableListOf<TelegramMediaPost>()

            for (i in 0 until results.length()) {
                val update = results.optJSONObject(i) ?: continue
                val updateId = update.optLong("update_id", 0L)
                if (updateId > highestUpdate) highestUpdate = updateId

                val channelPost = update.optJSONObject("channel_post")
                    ?: update.optJSONObject("edited_channel_post")
                val regularMessage = update.optJSONObject("message")

                val messageObj: JSONObject
                var isForwarded = false

                if (channelPost != null) {
                    val chatObj = channelPost.optJSONObject("chat") ?: continue
                    if (!matchesTargetChat(chatObj, resolvedChatId, resolvedUsername)) continue
                    messageObj = channelPost
                } else if (regularMessage != null) {
                    val directChat = regularMessage.optJSONObject("chat")
                    val forwardOriginChat = regularMessage.optJSONObject("forward_origin")?.optJSONObject("chat")
                        ?: regularMessage.optJSONObject("forward_from_chat")

                    val matchesDirect = directChat != null && matchesTargetChat(directChat, resolvedChatId, resolvedUsername)
                    val matchesForward = forwardOriginChat != null && matchesTargetChat(forwardOriginChat, resolvedChatId, resolvedUsername)

                    if (!matchesDirect && !matchesForward) continue
                    isForwarded = matchesForward && !matchesDirect
                    messageObj = regularMessage
                } else {
                    continue
                }

                val parsed = parseMediaFromMessage(
                    updateId = updateId,
                    message = messageObj,
                    isForwarded = isForwarded
                )
                if (parsed != null) {
                    posts += parsed
                }
            }

            TelegramSyncFetchResult(
                ok = true,
                posts = posts,
                highestUpdateId = highestUpdate,
                matchedChatTitle = resolvedTitle
            )
        } catch (e: Exception) {
            TelegramSyncFetchResult(
                ok = false,
                error = e.localizedMessage ?: "Network error while syncing from Telegram"
            )
        }
    }

    private fun matchesTargetChat(
        chatObj: JSONObject,
        targetId: Long?,
        targetUsername: String?
    ): Boolean {
        val chatId = chatObj.optLong("id", 0L)
        if (targetId != null && chatId == targetId) return true
        val username = chatObj.optString("username").trim().lowercase()
        if (!targetUsername.isNullOrBlank() && username.isNotBlank() && username == targetUsername) return true
        return false
    }

    private fun parseMediaFromMessage(
        updateId: Long,
        message: JSONObject,
        isForwarded: Boolean
    ): TelegramMediaPost? {
        val messageId = message.optLong("message_id", -1L)
        if (messageId <= 0L) return null
        val chatId = message.optJSONObject("chat")?.optLong("id", 0L) ?: 0L
        val originalDate = message.optJSONObject("forward_origin")?.optLong("date", 0L)
            ?.takeIf { it > 0L }
            ?: message.optLong("forward_date", 0L).takeIf { it > 0L }
            ?: message.optLong("date", System.currentTimeMillis() / 1000L)
        val caption = message.optString("caption", "").trim()

        val photoArr = message.optJSONArray("photo")
        if (photoArr != null && photoArr.length() > 0) {
            val best = photoArr.getJSONObject(photoArr.length() - 1)
            val fid = best.optString("file_id")
            if (fid.isNotBlank()) {
                val safeName = buildMediaFileName(caption, "tg_photo_$messageId", "jpg")
                return TelegramMediaPost(
                    updateId = updateId,
                    messageId = messageId,
                    chatId = chatId,
                    dateSeconds = originalDate,
                    fileId = fid,
                    fileUniqueId = best.optString("file_unique_id").ifBlank { null },
                    fileName = safeName,
                    mimeType = "image/jpeg",
                    fileSize = best.optLong("file_size", 0L),
                    caption = caption,
                    isForwardedFromChannel = isForwarded
                )
            }
        }

        message.optJSONObject("document")?.let { doc ->
            val fid = doc.optString("file_id")
            if (fid.isNotBlank()) {
                val rawName = doc.optString("file_name").ifBlank { "tg_file_$messageId" }
                val mime = doc.optString("mime_type").ifBlank { "application/octet-stream" }
                return TelegramMediaPost(
                    updateId = updateId,
                    messageId = messageId,
                    chatId = chatId,
                    dateSeconds = originalDate,
                    fileId = fid,
                    fileUniqueId = doc.optString("file_unique_id").ifBlank { null },
                    fileName = rawName,
                    mimeType = mime,
                    fileSize = doc.optLong("file_size", 0L),
                    caption = caption,
                    isForwardedFromChannel = isForwarded
                )
            }
        }

        message.optJSONObject("video")?.let { vid ->
            val fid = vid.optString("file_id")
            if (fid.isNotBlank()) {
                val rawName = vid.optString("file_name").ifBlank {
                    buildMediaFileName(caption, "tg_video_$messageId", "mp4")
                }
                val mime = vid.optString("mime_type").ifBlank { "video/mp4" }
                return TelegramMediaPost(
                    updateId = updateId,
                    messageId = messageId,
                    chatId = chatId,
                    dateSeconds = originalDate,
                    fileId = fid,
                    fileUniqueId = vid.optString("file_unique_id").ifBlank { null },
                    fileName = rawName,
                    mimeType = mime,
                    fileSize = vid.optLong("file_size", 0L),
                    caption = caption,
                    isForwardedFromChannel = isForwarded
                )
            }
        }

        message.optJSONObject("audio")?.let { aud ->
            val fid = aud.optString("file_id")
            if (fid.isNotBlank()) {
                val rawName = aud.optString("file_name").ifBlank {
                    buildMediaFileName(caption, "tg_audio_$messageId", "mp3")
                }
                val mime = aud.optString("mime_type").ifBlank { "audio/mpeg" }
                return TelegramMediaPost(
                    updateId = updateId,
                    messageId = messageId,
                    chatId = chatId,
                    dateSeconds = originalDate,
                    fileId = fid,
                    fileUniqueId = aud.optString("file_unique_id").ifBlank { null },
                    fileName = rawName,
                    mimeType = mime,
                    fileSize = aud.optLong("file_size", 0L),
                    caption = caption,
                    isForwardedFromChannel = isForwarded
                )
            }
        }

        return null
    }

    private fun buildMediaFileName(caption: String, fallbackBase: String, ext: String): String {
        val cleanedCaption = caption
            .replace(Regex("[^A-Za-z0-9_\\- ]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(28)
        val base = if (cleanedCaption.length >= 3) cleanedCaption else fallbackBase
        return if (base.lowercase().endsWith(".$ext")) base else "$base.$ext"
    }

    private class ProgressFileRequestBody(
        private val file: File,
        private val onProgress: (written: Long, total: Long) -> Unit,
        private val contentMimeType: String = "application/octet-stream"
    ) : RequestBody() {
        override fun contentType() = runCatching { contentMimeType.toMediaType() }
            .getOrElse { "application/octet-stream".toMediaType() }

        override fun contentLength(): Long = file.length()

        override fun writeTo(sink: BufferedSink) {
            val total = file.length()
            val buf = ByteArray(256 * 1024)
            var uploaded = 0L
            var lastEmitMs = 0L
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    sink.write(buf, 0, read)
                    uploaded += read
                    val now = System.currentTimeMillis()
                    if (now - lastEmitMs >= 120L || uploaded >= total) {
                        lastEmitMs = now
                        onProgress(uploaded, total)
                    }
                }
            }
        }
    }
}
