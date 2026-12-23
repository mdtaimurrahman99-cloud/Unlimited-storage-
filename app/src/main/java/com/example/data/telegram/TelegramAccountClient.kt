package com.example.data.telegram

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

sealed interface TelegramAccountAuthState {
    data object Idle : TelegramAccountAuthState
    data class Connecting(val message: String = "Connecting to Telegram...") : TelegramAccountAuthState
    data object WaitPhoneNumber : TelegramAccountAuthState
    data class WaitCode(val phoneNumber: String, val codeLength: Int = 5) : TelegramAccountAuthState
    data class WaitPassword(val hint: String = "") : TelegramAccountAuthState
    data class Ready(
        val userId: Long,
        val displayName: String,
        val username: String,
        val phone: String
    ) : TelegramAccountAuthState
    data class Error(val message: String) : TelegramAccountAuthState
}

data class SavedMessagesUploadResult(
    val ok: Boolean,
    val messageId: Long? = null,
    val remoteFileId: String? = null,
    val tdFileId: Int? = null,
    val error: String? = null
)

data class SavedMessagesMediaItem(
    val messageId: Long,
    val dateSeconds: Long,
    val tdFileId: Int,
    val remoteFileId: String,
    val fileUniqueId: String?,
    val fileName: String,
    val mimeType: String,
    val fileSize: Long,
    val caption: String
)

/**
 * Resolves Telegram MTProto API credentials from BuildConfig (populated from `.env` /
 * AI Studio Secrets panel via the Secrets Gradle Plugin), falling back to any previously
 * encrypted DataStore value. Never hardcodes credentials in source code.
 */
object TelegramBuildCredentials {
    fun resolveApiId(
        rawBuildConfig: String = "",
        savedFallback: String = ""
    ): Int {
        val fromBuild = cleanPlaceholder(rawBuildConfig).toIntOrNull() ?: 0
        if (fromBuild > 0) return fromBuild
        return savedFallback.trim().toIntOrNull()?.takeIf { it > 0 } ?: 0
    }

    fun resolveApiHash(
        rawBuildConfig: String = "",
        savedFallback: String = ""
    ): String {
        val fromBuild = cleanPlaceholder(rawBuildConfig)
        if (fromBuild.length >= 8) return fromBuild
        return savedFallback.trim().takeIf { it.length >= 8 }.orEmpty()
    }

    fun isConfigured(savedApiId: String = "", savedApiHash: String = ""): Boolean =
        resolveApiId(savedFallback = savedApiId) > 0 &&
            resolveApiHash(savedFallback = savedApiHash).length >= 8

    private fun cleanPlaceholder(value: String): String {
        val trimmed = value.trim().trim('"')
        if (
            trimmed.isEmpty() ||
            trimmed.startsWith("YOUR_", ignoreCase = true) ||
            trimmed.startsWith("MY_", ignoreCase = true)
        ) {
            return ""
        }
        return trimmed
    }
}

/**
 * Real MTProto client backed by TDLib (`io.github.tdlib-android:core`).
 * Authenticates directly into the user's personal Telegram account and uses
 * Saved Messages (chat_id == currentUserId) for cloud file storage.
 *
 * App API credentials (TELEGRAM_API_ID, TELEGRAM_API_HASH) are injected at build
 * time from AI Studio Secrets via BuildConfig — never hardcoded in source code.
 */
class TelegramAccountClient(private val context: Context) {

    private val _authState = MutableStateFlow<TelegramAccountAuthState>(TelegramAccountAuthState.Idle)
    val authState: StateFlow<TelegramAccountAuthState> = _authState.asStateFlow()

    @Volatile
    private var client: Client? = null

    @Volatile
    private var currentApiId: Int = 0

    @Volatile
    private var currentApiHash: String = ""

    @Volatile
    private var currentUserId: Long = 0L

    @Volatile
    private var lastSubmittedPhone: String = ""

    private val starting = AtomicBoolean(false)

    private val pendingUploads = ConcurrentHashMap<Long, CompletableDeferred<SavedMessagesUploadResult>>()
    private val pendingUploadCallbacks = ConcurrentHashMap<Int, (Long, Long) -> Unit>()
    private val fileProgressListeners = ConcurrentHashMap<Int, (Long, Long) -> Unit>()
    private val sendTempToLocalFileId = ConcurrentHashMap<Long, Int>()

    private val tdlibRootDir: File
        get() = File(context.filesDir, "tdlib").apply { mkdirs() }

    private val tdlibFilesDir: File
        get() = File(tdlibRootDir, "files").apply { mkdirs() }

    fun hasExistingSession(): Boolean {
        val dbDir = tdlibRootDir
        return dbDir.exists() && dbDir.listFiles()?.any {
            it.name.endsWith(".sqlite") || it.name == "td.binlog"
        } == true
    }

    val isReady: Boolean
        get() = _authState.value is TelegramAccountAuthState.Ready && currentUserId != 0L

    val activeUserId: Long
        get() = currentUserId

    private fun ensureTdlibLoaded(): Result<Unit> = runCatching {
        runCatching { System.loadLibrary("tdjson") }
        runCatching { System.loadLibrary("tdjni") }
        Unit
    }

    suspend fun start(apiId: Int, apiHash: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (apiId <= 0 || apiHash.trim().length < 8) {
            val msg = "Telegram app keys are not configured yet. Set TELEGRAM_API_ID and TELEGRAM_API_HASH in the AI Studio Secrets panel and rebuild."
            _authState.value = TelegramAccountAuthState.Error(msg)
            return@withContext Result.failure(IllegalArgumentException(msg))
        }
        currentApiId = apiId
        currentApiHash = apiHash.trim()

        if (client != null) {
            // If already created and ready, refresh user profile.
            if (isReady) return@withContext Result.success(Unit)
            // Otherwise let state handler drive the existing client.
            return@withContext Result.success(Unit)
        }

        if (!starting.compareAndSet(false, true)) {
            return@withContext Result.success(Unit)
        }

        _authState.value = TelegramAccountAuthState.Connecting("Starting Telegram engine...")
        try {
            ensureTdlibLoaded()
            val instance = Client.create(
                { update -> handleIncomingUpdate(update) },
                { err ->
                    val detail = err?.localizedMessage ?: "TDLib runtime error"
                    _authState.value = TelegramAccountAuthState.Error(detail)
                },
                { err ->
                    val detail = err?.localizedMessage ?: "TDLib update error"
                    _authState.value = TelegramAccountAuthState.Error(detail)
                }
            )
            client = instance
            // Lower verbose logging inside TDLib
            sendRaw(instance, TdApi.SetLogVerbosityLevel().apply { newVerbosityLevel = 1 })
            Result.success(Unit)
        } catch (t: Throwable) {
            val msg = "Could not start Telegram engine: ${t.localizedMessage ?: t.javaClass.simpleName}"
            _authState.value = TelegramAccountAuthState.Error(msg)
            Result.failure(t)
        } finally {
            starting.set(false)
        }
    }

    suspend fun restoreIfSessionExists(apiId: Int, apiHash: String) {
        if (apiId > 0 && apiHash.isNotBlank() && hasExistingSession() && client == null) {
            start(apiId, apiHash)
        }
    }

    suspend fun submitPhoneNumber(phone: String): Result<Unit> = withContext(Dispatchers.IO) {
        val c = client ?: return@withContext Result.failure(
            IllegalStateException("Telegram engine not started yet.")
        )
        val clean = phone.trim()
        if (clean.length < 7) {
            return@withContext Result.failure(IllegalArgumentException("Enter full phone number with country code (e.g. +8801...)."))
        }
        lastSubmittedPhone = clean
        _authState.value = TelegramAccountAuthState.Connecting("Sending verification code...")
        val req = TdApi.SetAuthenticationPhoneNumber().apply {
            phoneNumber = clean
            settings = TdApi.PhoneNumberAuthenticationSettings()
        }
        val res = sendAwait(c, req)
        if (res is TdApi.Error) {
            val errMsg = formatTdError(res)
            _authState.value = TelegramAccountAuthState.WaitPhoneNumber
            Result.failure(IllegalStateException(errMsg))
        } else {
            Result.success(Unit)
        }
    }

    suspend fun submitAuthCode(code: String): Result<Unit> = withContext(Dispatchers.IO) {
        val c = client ?: return@withContext Result.failure(
            IllegalStateException("Telegram engine not started yet.")
        )
        val clean = code.trim()
        if (clean.length < 4) {
            return@withContext Result.failure(IllegalArgumentException("Enter the verification code sent to your Telegram app."))
        }
        _authState.value = TelegramAccountAuthState.Connecting("Verifying code...")
        val req = TdApi.CheckAuthenticationCode().apply {
            this.code = clean
        }
        val res = sendAwait(c, req)
        if (res is TdApi.Error) {
            val errMsg = formatTdError(res)
            _authState.value = TelegramAccountAuthState.WaitCode(lastSubmittedPhone)
            Result.failure(IllegalStateException(errMsg))
        } else {
            Result.success(Unit)
        }
    }

    suspend fun submitPassword(password: String): Result<Unit> = withContext(Dispatchers.IO) {
        val c = client ?: return@withContext Result.failure(
            IllegalStateException("Telegram engine not started yet.")
        )
        if (password.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter your 2FA cloud password."))
        }
        _authState.value = TelegramAccountAuthState.Connecting("Checking 2FA password...")
        val req = TdApi.CheckAuthenticationPassword().apply {
            this.password = password
        }
        val res = sendAwait(c, req)
        if (res is TdApi.Error) {
            val errMsg = formatTdError(res)
            _authState.value = TelegramAccountAuthState.WaitPassword("")
            Result.failure(IllegalStateException(errMsg))
        } else {
            Result.success(Unit)
        }
    }

    suspend fun resendAuthCode(): Result<Unit> = withContext(Dispatchers.IO) {
        val c = client ?: return@withContext Result.failure(
            IllegalStateException("Telegram engine not started yet.")
        )
        val res = sendAwait(c, TdApi.ResendAuthenticationCode())
        if (res is TdApi.Error) Result.failure(IllegalStateException(formatTdError(res)))
        else Result.success(Unit)
    }

    suspend fun logOut(): Result<Unit> = withContext(Dispatchers.IO) {
        val c = client
        currentUserId = 0L
        lastSubmittedPhone = ""
        if (c != null) {
            sendAwait(c, TdApi.LogOut())
            client = null
        }
        runCatching { tdlibRootDir.deleteRecursively() }
        _authState.value = TelegramAccountAuthState.Idle
        Result.success(Unit)
    }

    private suspend fun ensureSavedMessagesChat(c: Client): Long? {
        if (currentUserId == 0L) {
            val me = sendAwait(c, TdApi.GetMe())
            if (me is TdApi.User) {
                currentUserId = me.id
            } else {
                return null
            }
        }
        val chatRes = sendAwait(
            c,
            TdApi.CreatePrivateChat().apply {
                userId = currentUserId
                force = false
            }
        )
        return when (chatRes) {
            is TdApi.Chat -> chatRes.id
            else -> currentUserId
        }
    }

    suspend fun uploadFileToSavedMessages(
        file: File,
        fileName: String,
        mimeType: String,
        caption: String,
        isEncrypted: Boolean = false,
        onProgress: (written: Long, total: Long) -> Unit = { _, _ -> }
    ): SavedMessagesUploadResult = withContext(Dispatchers.IO) {
        val c = client ?: return@withContext SavedMessagesUploadResult(
            ok = false,
            error = "Telegram account not logged in."
        )
        if (!isReady) {
            return@withContext SavedMessagesUploadResult(
                ok = false,
                error = "Telegram account session is not ready."
            )
        }
        if (!file.exists() || file.length() <= 0L) {
            return@withContext SavedMessagesUploadResult(
                ok = false,
                error = "Local file is missing or empty."
            )
        }
        val savedChatId = ensureSavedMessagesChat(c) ?: return@withContext SavedMessagesUploadResult(
            ok = false,
            error = "Could not open Saved Messages chat."
        )

        val formattedCaption = TdApi.FormattedText().apply {
            text = caption.take(1024)
            entities = emptyArray()
        }
        val inputLocal = TdApi.InputFileLocal().apply {
            path = file.absolutePath
        }
        val lowerMime = mimeType.lowercase(Locale.ROOT)
        val lowerName = fileName.lowercase(Locale.ROOT)
        val isPhotoCandidate = !isEncrypted &&
            file.length() <= 10L * 1024L * 1024L &&
            (lowerMime == "image/jpeg" || lowerMime == "image/png" || lowerMime == "image/webp" ||
                lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") ||
                lowerName.endsWith(".png") || lowerName.endsWith(".webp"))
        val isVideoCandidate = !isEncrypted &&
            (lowerMime.startsWith("video/") ||
                lowerName.endsWith(".mp4") || lowerName.endsWith(".mov") || lowerName.endsWith(".mkv"))

        val content: TdApi.InputMessageContent = when {
            isPhotoCandidate -> TdApi.InputMessagePhoto().apply {
                photo = TdApi.InputPhoto().apply {
                    photo = inputLocal
                }
                this.caption = formattedCaption
            }
            isVideoCandidate -> TdApi.InputMessageVideo().apply {
                video = TdApi.InputVideo().apply {
                    video = inputLocal
                    supportsStreaming = true
                }
                this.caption = formattedCaption
            }
            else -> TdApi.InputMessageDocument().apply {
                document = TdApi.InputDocument().apply {
                    document = inputLocal
                    disableContentTypeDetection = true
                }
                this.caption = formattedCaption
            }
        }

        val sendReq = TdApi.SendMessage().apply {
            chatId = savedChatId
            inputMessageContent = content
        }
        val initialResp = sendAwait(c, sendReq)
        if (initialResp is TdApi.Error) {
            return@withContext SavedMessagesUploadResult(
                ok = false,
                error = formatTdError(initialResp)
            )
        }
        val pendingMsg = initialResp as? TdApi.Message ?: return@withContext SavedMessagesUploadResult(
            ok = false,
            error = "Unexpected response from TDLib while sending."
        )

        // If already delivered synchronously (rare), return immediately
        if (pendingMsg.sendingState == null) {
            val extracted = extractFileInfo(pendingMsg.content)
            return@withContext SavedMessagesUploadResult(
                ok = true,
                messageId = pendingMsg.id,
                remoteFileId = extracted?.remoteFileId,
                tdFileId = extracted?.tdFileId
            )
        }

        val tempMsgId = pendingMsg.id
        val deferred = CompletableDeferred<SavedMessagesUploadResult>()
        pendingUploads[tempMsgId] = deferred
        extractFileInfo(pendingMsg.content)?.tdFileId?.let { tdId ->
            sendTempToLocalFileId[tempMsgId] = tdId
            pendingUploadCallbacks[tdId] = onProgress
            fileProgressListeners[tdId] = onProgress
        }

        try {
            val timeoutMs = ((file.length() / (25L * 1024L)) * 1000L).coerceIn(90_000L, 45 * 60_000L)
            val result = withTimeoutOrNull(timeoutMs) { deferred.await() }
            result ?: SavedMessagesUploadResult(
                ok = false,
                error = "Timed out uploading '${fileName}' to Saved Messages."
            )
        } finally {
            pendingUploads.remove(tempMsgId)
            sendTempToLocalFileId.remove(tempMsgId)?.let { tdId ->
                pendingUploadCallbacks.remove(tdId)
                fileProgressListeners.remove(tdId)
            }
        }
    }

    suspend fun listSavedMessagesFiles(
        maxMessagesToScan: Int = 300
    ): Result<List<SavedMessagesMediaItem>> = withContext(Dispatchers.IO) {
        val c = client ?: return@withContext Result.failure(
            IllegalStateException("Telegram account not logged in.")
        )
        if (!isReady) {
            return@withContext Result.failure(
                IllegalStateException("Telegram account session is not ready.")
            )
        }
        val savedChatId = ensureSavedMessagesChat(c) ?: return@withContext Result.failure(
            IllegalStateException("Could not open Saved Messages chat.")
        )

        val collected = mutableListOf<SavedMessagesMediaItem>()
        var fromMsgId = 0L
        var scanned = 0
        val batchSize = 50

        while (scanned < maxMessagesToScan) {
            val req = TdApi.GetChatHistory().apply {
                chatId = savedChatId
                fromMessageId = fromMsgId
                offset = 0
                limit = batchSize
                onlyLocal = false
            }
            val resp = sendAwait(c, req)
            if (resp is TdApi.Error) {
                if (collected.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException(formatTdError(resp)))
                }
                break
            }
            val messagesObj = resp as? TdApi.Messages ?: break
            val msgs = messagesObj.messages ?: break
            if (msgs.isEmpty()) break

            msgs.forEach { msg ->
                parseSavedMessageMedia(msg)?.let { collected += it }
            }
            scanned += msgs.size
            val lastId = msgs.last().id
            if (lastId == fromMsgId || msgs.size < batchSize) break
            fromMsgId = lastId
        }
        Result.success(collected)
    }

    suspend fun downloadSavedMessageFile(
        remoteFileId: String?,
        tdFileId: Int?,
        destination: File,
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> }
    ): Boolean = withContext(Dispatchers.IO) {
        val c = client ?: return@withContext false
        if (!isReady) return@withContext false

        val resolvedTdId = tdFileId?.takeIf { it > 0 } ?: run {
            if (remoteFileId.isNullOrBlank()) return@withContext false
            val remoteObj = sendAwait(
                c,
                TdApi.GetRemoteFile().apply {
                    this.remoteFileId = remoteFileId
                    fileType = TdApi.FileTypeNone()
                }
            )
            (remoteObj as? TdApi.File)?.id ?: return@withContext false
        }

        fileProgressListeners[resolvedTdId] = onProgress
        return@withContext try {
            val dlResp = sendAwait(
                c,
                TdApi.DownloadFile().apply {
                    fileId = resolvedTdId
                    priority = 32
                    offset = 0
                    limit = 0
                    synchronous = true
                }
            )
            val fileObj = dlResp as? TdApi.File ?: return@withContext false
            val localPath = fileObj.local?.path
            if (localPath.isNullOrBlank()) return@withContext false
            val src = File(localPath)
            if (!src.exists() || src.length() <= 0L) return@withContext false
            destination.parentFile?.mkdirs()
            src.copyTo(destination, overwrite = true)
            destination.exists() && destination.length() > 0L
        } catch (_: Exception) {
            false
        } finally {
            fileProgressListeners.remove(resolvedTdId)
        }
    }

    suspend fun deleteSavedMessage(messageId: Long): Boolean = withContext(Dispatchers.IO) {
        val c = client ?: return@withContext false
        if (!isReady || messageId <= 0L) return@withContext false
        val savedChatId = ensureSavedMessagesChat(c) ?: return@withContext false
        val resp = sendAwait(
            c,
            TdApi.DeleteMessages().apply {
                chatId = savedChatId
                messageIds = longArrayOf(messageId)
                revoke = true
            }
        )
        resp is TdApi.Ok
    }

    private fun handleIncomingUpdate(update: TdApi.Object) {
        when (update) {
            is TdApi.UpdateAuthorizationState -> handleAuthState(update.authorizationState)
            is TdApi.UpdateFile -> {
                val f = update.file ?: return
                val listener = fileProgressListeners[f.id] ?: pendingUploadCallbacks[f.id]
                if (listener != null) {
                    val total = maxOf(f.expectedSize, f.size).coerceAtLeast(1L)
                    val done = if (f.remote?.isUploadingActive == true || f.remote?.isUploadingCompleted == true) {
                        f.remote.uploadedSize
                    } else {
                        f.local?.downloadedSize ?: 0L
                    }
                    listener(done, total)
                }
            }
            is TdApi.UpdateMessageSendSucceeded -> {
                val tempId = update.oldMessageId
                val msg = update.message
                val deferred = pendingUploads.remove(tempId)
                if (deferred != null && msg != null) {
                    val info = extractFileInfo(msg.content)
                    deferred.complete(
                        SavedMessagesUploadResult(
                            ok = true,
                            messageId = msg.id,
                            remoteFileId = info?.remoteFileId,
                            tdFileId = info?.tdFileId
                        )
                    )
                }
            }
            is TdApi.UpdateMessageSendFailed -> {
                val tempId = update.oldMessageId
                val deferred = pendingUploads.remove(tempId)
                if (deferred != null) {
                    val errText = update.error?.message?.ifBlank { null }
                        ?: "Upload failed (code ${update.error?.code ?: -1})"
                    deferred.complete(
                        SavedMessagesUploadResult(
                            ok = false,
                            error = errText
                        )
                    )
                }
            }
        }
    }

    private fun handleAuthState(state: TdApi.AuthorizationState?) {
        val c = client ?: return
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                val params = TdApi.SetTdlibParameters().apply {
                    useTestDc = false
                    databaseDirectory = tdlibRootDir.absolutePath
                    filesDirectory = tdlibFilesDir.absolutePath
                    useFileDatabase = true
                    useChatInfoDatabase = true
                    useMessageDatabase = true
                    useSecretChats = false
                    apiId = currentApiId
                    apiHash = currentApiHash
                    systemLanguageCode = Locale.getDefault().language.ifBlank { "en" }
                    deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android" }
                    systemVersion = Build.VERSION.RELEASE ?: "Android"
                    applicationVersion = "1.0"
                }
                c.send(params) { resp ->
                    if (resp is TdApi.Error) {
                        _authState.value = TelegramAccountAuthState.Error(formatTdError(resp))
                    }
                }
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                currentUserId = 0L
                _authState.value = TelegramAccountAuthState.WaitPhoneNumber
            }
            is TdApi.AuthorizationStateWaitCode -> {
                val len = when (val t = state.codeInfo?.type) {
                    is TdApi.AuthenticationCodeTypeTelegramMessage -> t.length
                    is TdApi.AuthenticationCodeTypeSms -> t.length
                    else -> 5
                }
                val phone = state.codeInfo?.phoneNumber?.ifBlank { lastSubmittedPhone } ?: lastSubmittedPhone
                _authState.value = TelegramAccountAuthState.WaitCode(phoneNumber = phone, codeLength = len)
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                _authState.value = TelegramAccountAuthState.WaitPassword(hint = state.passwordHint.orEmpty())
            }
            is TdApi.AuthorizationStateReady -> {
                c.send(TdApi.GetMe()) { obj ->
                    if (obj is TdApi.User) {
                        currentUserId = obj.id
                        val fullName = listOf(obj.firstName, obj.lastName)
                            .filter { !it.isNullOrBlank() }
                            .joinToString(" ")
                            .ifBlank { "Telegram User" }
                        val uname = obj.usernames?.activeUsernames?.firstOrNull().orEmpty()
                        val phone = obj.phoneNumber?.takeIf { it.isNotBlank() }?.let {
                            if (it.startsWith("+")) it else "+$it"
                        } ?: lastSubmittedPhone
                        _authState.value = TelegramAccountAuthState.Ready(
                            userId = obj.id,
                            displayName = fullName,
                            username = uname,
                            phone = phone
                        )
                    } else if (obj is TdApi.Error) {
                        _authState.value = TelegramAccountAuthState.Error(formatTdError(obj))
                    }
                }
            }
            is TdApi.AuthorizationStateLoggingOut -> {
                currentUserId = 0L
                _authState.value = TelegramAccountAuthState.Connecting("Logging out...")
            }
            is TdApi.AuthorizationStateClosing -> {
                _authState.value = TelegramAccountAuthState.Connecting("Closing session...")
            }
            is TdApi.AuthorizationStateClosed -> {
                client = null
                currentUserId = 0L
                _authState.value = TelegramAccountAuthState.Idle
            }
            else -> Unit
        }
    }

    private data class ExtractedTdFile(
        val tdFileId: Int,
        val remoteFileId: String,
        val fileUniqueId: String?,
        val fileSize: Long
    )

    private fun extractFileInfo(content: TdApi.MessageContent?): ExtractedTdFile? = when (content) {
        is TdApi.MessageDocument -> content.document?.document?.let { f ->
            ExtractedTdFile(f.id, f.remote?.id.orEmpty(), f.remote?.uniqueId, maxOf(f.expectedSize, f.size))
        }
        is TdApi.MessageVideo -> content.video?.video?.let { f ->
            ExtractedTdFile(f.id, f.remote?.id.orEmpty(), f.remote?.uniqueId, maxOf(f.expectedSize, f.size))
        }
        is TdApi.MessagePhoto -> content.photo?.sizes?.lastOrNull()?.photo?.let { f ->
            ExtractedTdFile(f.id, f.remote?.id.orEmpty(), f.remote?.uniqueId, maxOf(f.expectedSize, f.size))
        }
        is TdApi.MessageAudio -> content.audio?.audio?.let { f ->
            ExtractedTdFile(f.id, f.remote?.id.orEmpty(), f.remote?.uniqueId, maxOf(f.expectedSize, f.size))
        }
        else -> null
    }

    private fun parseSavedMessageMedia(msg: TdApi.Message): SavedMessagesMediaItem? {
        val dateSec = msg.date.toLong()
        return when (val content = msg.content) {
            is TdApi.MessagePhoto -> {
                val best = content.photo?.sizes?.lastOrNull()?.photo ?: return null
                val remoteId = best.remote?.id.orEmpty()
                if (remoteId.isBlank()) return null
                val cap = content.caption?.text.orEmpty().trim()
                val name = buildSafeName(cap, "saved_photo_${msg.id}", "jpg")
                SavedMessagesMediaItem(
                    messageId = msg.id,
                    dateSeconds = dateSec,
                    tdFileId = best.id,
                    remoteFileId = remoteId,
                    fileUniqueId = best.remote?.uniqueId,
                    fileName = name,
                    mimeType = "image/jpeg",
                    fileSize = maxOf(best.expectedSize, best.size),
                    caption = cap
                )
            }
            is TdApi.MessageVideo -> {
                val vid = content.video ?: return null
                val f = vid.video ?: return null
                val remoteId = f.remote?.id.orEmpty()
                if (remoteId.isBlank()) return null
                val cap = content.caption?.text.orEmpty().trim()
                val name = vid.fileName?.ifBlank { null } ?: buildSafeName(cap, "saved_video_${msg.id}", "mp4")
                SavedMessagesMediaItem(
                    messageId = msg.id,
                    dateSeconds = dateSec,
                    tdFileId = f.id,
                    remoteFileId = remoteId,
                    fileUniqueId = f.remote?.uniqueId,
                    fileName = name,
                    mimeType = vid.mimeType?.ifBlank { null } ?: "video/mp4",
                    fileSize = maxOf(f.expectedSize, f.size),
                    caption = cap
                )
            }
            is TdApi.MessageDocument -> {
                val doc = content.document ?: return null
                val f = doc.document ?: return null
                val remoteId = f.remote?.id.orEmpty()
                if (remoteId.isBlank()) return null
                val cap = content.caption?.text.orEmpty().trim()
                val name = doc.fileName?.ifBlank { null } ?: "saved_file_${msg.id}"
                SavedMessagesMediaItem(
                    messageId = msg.id,
                    dateSeconds = dateSec,
                    tdFileId = f.id,
                    remoteFileId = remoteId,
                    fileUniqueId = f.remote?.uniqueId,
                    fileName = name,
                    mimeType = doc.mimeType?.ifBlank { null } ?: "application/octet-stream",
                    fileSize = maxOf(f.expectedSize, f.size),
                    caption = cap
                )
            }
            is TdApi.MessageAudio -> {
                val aud = content.audio ?: return null
                val f = aud.audio ?: return null
                val remoteId = f.remote?.id.orEmpty()
                if (remoteId.isBlank()) return null
                val cap = content.caption?.text.orEmpty().trim()
                val name = aud.fileName?.ifBlank { null } ?: buildSafeName(cap, "saved_audio_${msg.id}", "mp3")
                SavedMessagesMediaItem(
                    messageId = msg.id,
                    dateSeconds = dateSec,
                    tdFileId = f.id,
                    remoteFileId = remoteId,
                    fileUniqueId = f.remote?.uniqueId,
                    fileName = name,
                    mimeType = aud.mimeType?.ifBlank { null } ?: "audio/mpeg",
                    fileSize = maxOf(f.expectedSize, f.size),
                    caption = cap
                )
            }
            else -> null
        }
    }

    private fun buildSafeName(caption: String, fallback: String, ext: String): String {
        val cleaned = caption
            .replace(Regex("[^A-Za-z0-9_\\- ]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(28)
        val base = if (cleaned.length >= 3) cleaned else fallback
        return if (base.lowercase(Locale.ROOT).endsWith(".$ext")) base else "$base.$ext"
    }

    private fun formatTdError(err: TdApi.Error): String {
        return err.message?.ifBlank { null } ?: "Telegram error (${err.code})"
    }

    private fun sendRaw(c: Client, query: TdApi.Function<*>) {
        c.send(query) { /* fire and forget */ }
    }

    private suspend fun sendAwait(c: Client, query: TdApi.Function<*>): TdApi.Object =
        suspendCoroutine { cont ->
            c.send(query) { obj ->
                cont.resume(obj)
            }
        }
}
