package com.example.data.telegram

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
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
    val error: String? = null
)

class TelegramBotClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .build()

    suspend fun testConnection(botToken: String, chatId: String): TelegramConnectionResult =
        withContext(Dispatchers.IO) {
            if (botToken.isBlank() || chatId.isBlank()) {
                return@withContext TelegramConnectionResult(
                    ok = false,
                    message = "Bot Token and Chat/Channel ID are required."
                )
            }
            try {
                val meReq = Request.Builder()
                    .url("https://api.telegram.org/bot${botToken.trim()}/getMe")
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

                val chatReq = Request.Builder()
                    .url("https://api.telegram.org/bot${botToken.trim()}/getChat?chat_id=${chatId.trim()}")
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
                    message = "Network error: ${e.localizedMessage ?: "Unable to reach api.telegram.org"}"
                )
            }
        }

    suspend fun sendDocument(
        botToken: String,
        chatId: String,
        file: File,
        uploadFileName: String,
        caption: String? = null,
        onProgress: (written: Long, total: Long) -> Unit = { _, _ -> }
    ): TelegramUploadResult = withContext(Dispatchers.IO) {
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
                .url("https://api.telegram.org/bot${botToken.trim()}/sendDocument")
                .post(multipartBuilder.build())
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) {
                    return@withContext TelegramUploadResult(false, error = "HTTP ${resp.code}")
                }
                val json = JSONObject(raw)
                if (!json.optBoolean("ok", false)) {
                    return@withContext TelegramUploadResult(
                        ok = false,
                        error = json.optString("description", "Telegram upload rejected")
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
                    error = if (docId.isNullOrBlank()) "Missing file_id in Telegram response" else null
                )
            }
        } catch (e: Exception) {
            TelegramUploadResult(
                ok = false,
                error = e.localizedMessage ?: "Telegram upload failed"
            )
        }
    }

    suspend fun downloadFile(
        botToken: String,
        telegramFileId: String,
        destination: File,
        onProgress: (read: Long, total: Long) -> Unit = { _, _ -> }
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val infoReq = Request.Builder()
                .url("https://api.telegram.org/bot${botToken.trim()}/getFile?file_id=$telegramFileId")
                .get()
                .build()
            val infoBody = client.newCall(infoReq).execute().use { it.body?.string().orEmpty() }
            val infoJson = JSONObject(infoBody)
            if (!infoJson.optBoolean("ok", false)) return@withContext false

            val filePath = infoJson.getJSONObject("result").optString("file_path")
            if (filePath.isBlank()) return@withContext false

            val dlReq = Request.Builder()
                .url("https://api.telegram.org/file/bot${botToken.trim()}/$filePath")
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

    private class ProgressFileRequestBody(
        private val file: File,
        private val onProgress: (written: Long, total: Long) -> Unit
    ) : RequestBody() {
        override fun contentType() = "application/octet-stream".toMediaType()
        override fun contentLength(): Long = file.length()
        override fun writeTo(sink: BufferedSink) {
            val total = file.length()
            val buf = ByteArray(64 * 1024)
            var uploaded = 0L
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    sink.write(buf, 0, read)
                    uploaded += read
                    onProgress(uploaded, total)
                }
            }
        }
    }
}
