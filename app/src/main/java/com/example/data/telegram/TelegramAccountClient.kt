package com.example.data.telegram

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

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
 * Resolves Telegram MTProto API credentials without hardcoding secrets in source code.
 * Retained for compatibility while Telefy uses Bot API + Private Channel storage.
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
 * Lightweight disabled stub for legacy Saved Messages (TDLib) calls.
 * TDLib native binaries were removed after switching exclusively to Bot API + Private Channel,
 * keeping the APK much smaller and easier to install.
 */
class TelegramAccountClient(@Suppress("UNUSED_PARAMETER") private val context: Context) {

    private val _authState = MutableStateFlow<TelegramAccountAuthState>(TelegramAccountAuthState.Idle)
    val authState: StateFlow<TelegramAccountAuthState> = _authState.asStateFlow()

    val isReady: Boolean = false
    val activeUserId: Long = 0L

    fun hasExistingSession(): Boolean = false

    suspend fun start(
        @Suppress("UNUSED_PARAMETER") apiId: Int,
        @Suppress("UNUSED_PARAMETER") apiHash: String
    ): Result<Unit> {
        val msg = "Mobile login has been removed. Use Bot API + Private Channel instead."
        _authState.value = TelegramAccountAuthState.Error(msg)
        return Result.failure(UnsupportedOperationException(msg))
    }

    suspend fun restoreIfSessionExists(
        @Suppress("UNUSED_PARAMETER") apiId: Int,
        @Suppress("UNUSED_PARAMETER") apiHash: String
    ) = Unit

    suspend fun submitPhoneNumber(@Suppress("UNUSED_PARAMETER") phone: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Mobile login has been removed."))

    suspend fun submitAuthCode(@Suppress("UNUSED_PARAMETER") code: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Mobile login has been removed."))

    suspend fun submitPassword(@Suppress("UNUSED_PARAMETER") password: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Mobile login has been removed."))

    suspend fun resendAuthCode(): Result<Unit> =
        Result.failure(UnsupportedOperationException("Mobile login has been removed."))

    suspend fun logOut(): Result<Unit> {
        _authState.value = TelegramAccountAuthState.Idle
        return Result.success(Unit)
    }

    suspend fun uploadFileToSavedMessages(
        @Suppress("UNUSED_PARAMETER") file: File,
        @Suppress("UNUSED_PARAMETER") fileName: String,
        @Suppress("UNUSED_PARAMETER") mimeType: String,
        @Suppress("UNUSED_PARAMETER") caption: String,
        @Suppress("UNUSED_PARAMETER") isEncrypted: Boolean = false,
        @Suppress("UNUSED_PARAMETER") onProgress: (written: Long, total: Long) -> Unit = { _, _ -> }
    ): SavedMessagesUploadResult = SavedMessagesUploadResult(
        ok = false,
        error = "Use Bot API + Private Channel for cloud uploads."
    )

    suspend fun listSavedMessagesFiles(
        @Suppress("UNUSED_PARAMETER") maxMessagesToScan: Int = 300
    ): Result<List<SavedMessagesMediaItem>> =
        Result.success(emptyList())

    suspend fun downloadSavedMessageFile(
        @Suppress("UNUSED_PARAMETER") remoteFileId: String?,
        @Suppress("UNUSED_PARAMETER") tdFileId: Int?,
        @Suppress("UNUSED_PARAMETER") destination: File,
        @Suppress("UNUSED_PARAMETER") onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> }
    ): Boolean = false
}
