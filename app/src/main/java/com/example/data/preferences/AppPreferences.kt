package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.crypto.KeystoreSecretStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "telefy_prefs")

data class UserSettings(
    val isDarkTheme: Boolean = false,
    val themeStyle: String = "SILVER_GLASS",
    val themeMode: String = "LIGHT",
    val dynamicColors: Boolean = false,
    val animationsEnabled: Boolean = true,
    val showFoldersFirst: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val showFileExtensions: Boolean = true,
    val useRecycleBin: Boolean = true,
    val confirmBeforeDelete: Boolean = true,
    val appLockEnabled: Boolean = false,
    val chunkSizeMb: Int = 19,
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val customBotApiUrl: String = "",
    val telegramApiId: String = "",
    val telegramApiHash: String = "",
    val telegramAccountPhone: String = "",
    val telegramAccountUserId: Long = 0L,
    val telegramAccountDisplayName: String = "",
    val telegramAccountUsername: String = "",
    val telegramAccountConnected: Boolean = false,
    val cloudBackendMode: String = MODE_BOT_API,
    val lastSavedMsgSyncAt: Long = 0L,
    val compressPhotosOnUpload: Boolean = false,
    val autoBackupEnabled: Boolean = false,
    val autoSyncTelegramOnOpen: Boolean = true,
    val wifiOnlyUpload: Boolean = false,
    val chargingOnlyUpload: Boolean = false,
    val mobileDataLimitMb: Int = 0,
    val dailyMobileBytesUsed: Long = 0L,
    val lastMobileDataDay: String = "",
    val encryptAllFiles: Boolean = false,
    val lastPinnedIndexMsgId: Long = 0L,
    val lastIndexBackupAt: Long = 0L,
    val appLanguage: String = "system",
    val lastTelegramUpdateId: Long = 0L,
    val lastTelegramSyncAt: Long = 0L,
    val watchedFolderUris: Set<String> = emptySet(),
    val autoUploadWatchedFolders: Boolean = true,
    val lastWatchedFolderScanAt: Long = 0L,
    val seenWatchedDocKeys: Set<String> = emptySet(),
    val vaultPinHash: String? = null,
    val vaultPinSalt: String? = null,
    val vaultAutoLockSeconds: Int = 60,
    val viewMode: String = "LIST",
    val galleryColumns: Int = 3,
    val sortBy: String = "NAME",
    val sortAsc: Boolean = true,
    val isSeeded: Boolean = false,
    val samplePhotosSeededV2: Boolean = false
) {
    companion object {
        const val MODE_BOT_API = "BOT_API"
        const val MODE_ACCOUNT_SAVED = "ACCOUNT_SAVED"
        const val MODE_BOTH = "BOTH"
    }

    val isBotApiConfigured: Boolean
        get() = telegramBotToken.isNotBlank() && telegramChatId.isNotBlank()

    val isAccountConfigured: Boolean
        get() = telegramAccountConnected && telegramAccountUserId != 0L

    val isTelegramConfigured: Boolean
        get() = isBotApiConfigured || isAccountConfigured

    val usesBotApiUpload: Boolean
        get() = isBotApiConfigured && (
            cloudBackendMode == MODE_BOT_API ||
                cloudBackendMode == MODE_BOTH ||
                !isAccountConfigured
            )

    val usesSavedMessagesUpload: Boolean
        get() = isAccountConfigured && (
            cloudBackendMode == MODE_ACCOUNT_SAVED ||
                cloudBackendMode == MODE_BOTH ||
                !isBotApiConfigured
            )

    val activeCloudSummary: String
        get() = when {
            usesBotApiUpload && usesSavedMessagesUpload -> "Bot API + Saved Messages"
            usesSavedMessagesUpload -> "Saved Messages"
            usesBotApiUpload -> "Bot API + Channel"
            else -> "Not connected"
        }

    val isVaultConfigured: Boolean
        get() = !vaultPinHash.isNullOrBlank() && !vaultPinSalt.isNullOrBlank()
}

class AppPreferences(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val SHOW_FOLDERS_FIRST = booleanPreferencesKey("show_folders_first")
        val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        val SHOW_FILE_EXTENSIONS = booleanPreferencesKey("show_file_extensions")
        val USE_RECYCLE_BIN = booleanPreferencesKey("use_recycle_bin")
        val CONFIRM_BEFORE_DELETE = booleanPreferencesKey("confirm_before_delete")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val CHUNK_SIZE_MB = intPreferencesKey("chunk_size_mb")
        val TELEGRAM_TOKEN = stringPreferencesKey("telegram_bot_token")
        val TELEGRAM_CHAT_ID = stringPreferencesKey("telegram_chat_id")
        val CUSTOM_BOT_API_URL = stringPreferencesKey("custom_bot_api_url")
        val TELEGRAM_API_ID = stringPreferencesKey("telegram_api_id")
        val TELEGRAM_API_HASH = stringPreferencesKey("telegram_api_hash")
        val TELEGRAM_ACCOUNT_PHONE = stringPreferencesKey("telegram_account_phone")
        val TELEGRAM_ACCOUNT_USER_ID = longPreferencesKey("telegram_account_user_id")
        val TELEGRAM_ACCOUNT_DISPLAY_NAME = stringPreferencesKey("telegram_account_display_name")
        val TELEGRAM_ACCOUNT_USERNAME = stringPreferencesKey("telegram_account_username")
        val TELEGRAM_ACCOUNT_CONNECTED = booleanPreferencesKey("telegram_account_connected")
        val CLOUD_BACKEND_MODE = stringPreferencesKey("cloud_backend_mode")
        val LAST_SAVED_MSG_SYNC_AT = longPreferencesKey("last_saved_msg_sync_at")
        val COMPRESS_PHOTOS = booleanPreferencesKey("compress_photos")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_SYNC_TG = booleanPreferencesKey("auto_sync_tg_on_open")
        val WIFI_ONLY_UPLOAD = booleanPreferencesKey("wifi_only_upload")
        val CHARGING_ONLY_UPLOAD = booleanPreferencesKey("charging_only_upload")
        val MOBILE_DATA_LIMIT_MB = intPreferencesKey("mobile_data_limit_mb")
        val DAILY_MOBILE_BYTES = longPreferencesKey("daily_mobile_bytes_used")
        val LAST_MOBILE_DATA_DAY = stringPreferencesKey("last_mobile_data_day")
        val ENCRYPT_ALL_FILES = booleanPreferencesKey("encrypt_all_files")
        val LAST_PINNED_INDEX_MSG_ID = longPreferencesKey("last_pinned_index_msg_id")
        val LAST_INDEX_BACKUP_AT = longPreferencesKey("last_index_backup_at")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val LAST_TG_UPDATE_ID = longPreferencesKey("last_tg_update_id")
        val LAST_TG_SYNC_AT = longPreferencesKey("last_tg_sync_at")
        val WATCHED_FOLDER_URIS = stringSetPreferencesKey("watched_folder_uris")
        val AUTO_UPLOAD_WATCHED = booleanPreferencesKey("auto_upload_watched_folders")
        val LAST_FOLDER_SCAN_AT = longPreferencesKey("last_watched_folder_scan_at")
        val SEEN_WATCHED_DOC_KEYS = stringSetPreferencesKey("seen_watched_doc_keys")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val VAULT_AUTO_LOCK_SEC = intPreferencesKey("vault_auto_lock_sec")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val GALLERY_COLUMNS = intPreferencesKey("gallery_columns")
        val SORT_BY = stringPreferencesKey("sort_by")
        val SORT_ASC = booleanPreferencesKey("sort_asc")
        val IS_SEEDED = booleanPreferencesKey("is_seeded")
        val SAMPLE_PHOTOS_V2 = booleanPreferencesKey("sample_photos_v2")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val today = todayDayKey()
        val storedDay = prefs[Keys.LAST_MOBILE_DATA_DAY] ?: ""
        val dailyBytes = if (storedDay == today) prefs[Keys.DAILY_MOBILE_BYTES] ?: 0L else 0L

        val legacyDark = prefs[Keys.DARK_THEME] ?: false
        val storedMode = prefs[Keys.THEME_MODE] ?: if (legacyDark) "DARK" else "LIGHT"
        UserSettings(
            isDarkTheme = legacyDark,
            themeStyle = prefs[Keys.THEME_STYLE] ?: "SILVER_GLASS",
            themeMode = storedMode,
            dynamicColors = prefs[Keys.DYNAMIC_COLORS] ?: false,
            animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
            showFoldersFirst = prefs[Keys.SHOW_FOLDERS_FIRST] ?: true,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: false,
            showFileExtensions = prefs[Keys.SHOW_FILE_EXTENSIONS] ?: true,
            useRecycleBin = prefs[Keys.USE_RECYCLE_BIN] ?: true,
            confirmBeforeDelete = prefs[Keys.CONFIRM_BEFORE_DELETE] ?: true,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            chunkSizeMb = (prefs[Keys.CHUNK_SIZE_MB] ?: 19).coerceAtLeast(1),
            telegramBotToken = KeystoreSecretStore.decrypt(prefs[Keys.TELEGRAM_TOKEN]),
            telegramChatId = KeystoreSecretStore.decrypt(prefs[Keys.TELEGRAM_CHAT_ID]),
            customBotApiUrl = KeystoreSecretStore.decrypt(prefs[Keys.CUSTOM_BOT_API_URL]),
            telegramApiId = KeystoreSecretStore.decrypt(prefs[Keys.TELEGRAM_API_ID]),
            telegramApiHash = KeystoreSecretStore.decrypt(prefs[Keys.TELEGRAM_API_HASH]),
            telegramAccountPhone = KeystoreSecretStore.decrypt(prefs[Keys.TELEGRAM_ACCOUNT_PHONE]),
            telegramAccountUserId = prefs[Keys.TELEGRAM_ACCOUNT_USER_ID] ?: 0L,
            telegramAccountDisplayName = prefs[Keys.TELEGRAM_ACCOUNT_DISPLAY_NAME] ?: "",
            telegramAccountUsername = prefs[Keys.TELEGRAM_ACCOUNT_USERNAME] ?: "",
            telegramAccountConnected = prefs[Keys.TELEGRAM_ACCOUNT_CONNECTED] ?: false,
            cloudBackendMode = prefs[Keys.CLOUD_BACKEND_MODE] ?: UserSettings.MODE_BOT_API,
            lastSavedMsgSyncAt = prefs[Keys.LAST_SAVED_MSG_SYNC_AT] ?: 0L,
            compressPhotosOnUpload = prefs[Keys.COMPRESS_PHOTOS] ?: false,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP] ?: false,
            autoSyncTelegramOnOpen = prefs[Keys.AUTO_SYNC_TG] ?: true,
            wifiOnlyUpload = prefs[Keys.WIFI_ONLY_UPLOAD] ?: false,
            chargingOnlyUpload = prefs[Keys.CHARGING_ONLY_UPLOAD] ?: false,
            mobileDataLimitMb = prefs[Keys.MOBILE_DATA_LIMIT_MB] ?: 0,
            dailyMobileBytesUsed = dailyBytes,
            lastMobileDataDay = today,
            encryptAllFiles = prefs[Keys.ENCRYPT_ALL_FILES] ?: false,
            lastPinnedIndexMsgId = prefs[Keys.LAST_PINNED_INDEX_MSG_ID] ?: 0L,
            lastIndexBackupAt = prefs[Keys.LAST_INDEX_BACKUP_AT] ?: 0L,
            appLanguage = prefs[Keys.APP_LANGUAGE] ?: "system",
            lastTelegramUpdateId = prefs[Keys.LAST_TG_UPDATE_ID] ?: 0L,
            lastTelegramSyncAt = prefs[Keys.LAST_TG_SYNC_AT] ?: 0L,
            watchedFolderUris = prefs[Keys.WATCHED_FOLDER_URIS] ?: emptySet(),
            autoUploadWatchedFolders = prefs[Keys.AUTO_UPLOAD_WATCHED] ?: true,
            lastWatchedFolderScanAt = prefs[Keys.LAST_FOLDER_SCAN_AT] ?: 0L,
            seenWatchedDocKeys = prefs[Keys.SEEN_WATCHED_DOC_KEYS] ?: emptySet(),
            vaultPinHash = prefs[Keys.VAULT_PIN_HASH]?.let { KeystoreSecretStore.decrypt(it).ifBlank { null } },
            vaultPinSalt = prefs[Keys.VAULT_PIN_SALT]?.let { KeystoreSecretStore.decrypt(it).ifBlank { null } },
            vaultAutoLockSeconds = prefs[Keys.VAULT_AUTO_LOCK_SEC] ?: 60,
            viewMode = prefs[Keys.VIEW_MODE] ?: "LIST",
            galleryColumns = prefs[Keys.GALLERY_COLUMNS] ?: 3,
            sortBy = prefs[Keys.SORT_BY] ?: "NAME",
            sortAsc = prefs[Keys.SORT_ASC] ?: true,
            isSeeded = prefs[Keys.IS_SEEDED] ?: false,
            samplePhotosSeededV2 = prefs[Keys.SAMPLE_PHOTOS_V2] ?: false
        )
    }

    /**
     * Re-encrypts any legacy plaintext secrets in DataStore using AndroidKeyStore AES-256-GCM.
     */
    suspend fun migrateLegacyPlaintextSecrets() {
        val snapshot = context.dataStore.data.first()
        val secretKeys = listOf(
            Keys.TELEGRAM_TOKEN,
            Keys.TELEGRAM_CHAT_ID,
            Keys.CUSTOM_BOT_API_URL,
            Keys.TELEGRAM_API_ID,
            Keys.TELEGRAM_API_HASH,
            Keys.TELEGRAM_ACCOUNT_PHONE,
            Keys.VAULT_PIN_HASH,
            Keys.VAULT_PIN_SALT
        )
        val needsMigration = secretKeys.any { key ->
            val value = snapshot[key]
            !value.isNullOrEmpty() && !KeystoreSecretStore.isEncrypted(value)
        }
        if (needsMigration) {
            context.dataStore.edit { prefs ->
                secretKeys.forEach { key ->
                    val value = prefs[key]
                    if (!value.isNullOrEmpty() && !KeystoreSecretStore.isEncrypted(value)) {
                        val sealed = KeystoreSecretStore.encrypt(value)
                        if (sealed.isNotEmpty()) prefs[key] = sealed
                    }
                }
            }
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit {
            it[Keys.DARK_THEME] = enabled
            it[Keys.THEME_MODE] = if (enabled) "DARK" else "LIGHT"
        }
    }

    suspend fun setThemeStyle(style: String) {
        context.dataStore.edit { it[Keys.THEME_STYLE] = style }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit {
            it[Keys.THEME_MODE] = mode
            if (mode == "DARK") it[Keys.DARK_THEME] = true
            else if (mode == "LIGHT") it[Keys.DARK_THEME] = false
        }
    }

    suspend fun setDynamicColors(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLORS] = enabled }
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ANIMATIONS_ENABLED] = enabled }
    }

    suspend fun setShowFoldersFirst(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_FOLDERS_FIRST] = enabled }
    }

    suspend fun setShowHiddenFiles(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_HIDDEN_FILES] = enabled }
    }

    suspend fun setShowFileExtensions(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_FILE_EXTENSIONS] = enabled }
    }

    suspend fun setUseRecycleBin(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_RECYCLE_BIN] = enabled }
    }

    suspend fun setConfirmBeforeDelete(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CONFIRM_BEFORE_DELETE] = enabled }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setChunkSizeMb(sizeMb: Int) {
        context.dataStore.edit { it[Keys.CHUNK_SIZE_MB] = sizeMb.coerceAtLeast(1) }
    }

    suspend fun setTelegramCredentials(token: String, chatId: String, customBaseUrl: String? = null) {
        context.dataStore.edit {
            val cleanToken = token.trim()
            val cleanChat = chatId.trim()
            if (cleanToken.isEmpty()) it.remove(Keys.TELEGRAM_TOKEN)
            else it[Keys.TELEGRAM_TOKEN] = KeystoreSecretStore.encrypt(cleanToken)

            if (cleanChat.isEmpty()) it.remove(Keys.TELEGRAM_CHAT_ID)
            else it[Keys.TELEGRAM_CHAT_ID] = KeystoreSecretStore.encrypt(cleanChat)

            if (customBaseUrl != null) {
                val cleanUrl = customBaseUrl.trim()
                if (cleanUrl.isEmpty()) it.remove(Keys.CUSTOM_BOT_API_URL)
                else it[Keys.CUSTOM_BOT_API_URL] = KeystoreSecretStore.encrypt(cleanUrl)
            }
        }
    }

    suspend fun setCustomBotApiUrl(url: String) {
        context.dataStore.edit {
            val clean = url.trim()
            if (clean.isEmpty()) it.remove(Keys.CUSTOM_BOT_API_URL)
            else it[Keys.CUSTOM_BOT_API_URL] = KeystoreSecretStore.encrypt(clean)
        }
    }

    suspend fun setTelegramApiCredentials(apiId: String, apiHash: String) {
        context.dataStore.edit {
            val cleanId = apiId.trim()
            val cleanHash = apiHash.trim()
            if (cleanId.isEmpty()) it.remove(Keys.TELEGRAM_API_ID)
            else it[Keys.TELEGRAM_API_ID] = KeystoreSecretStore.encrypt(cleanId)
            if (cleanHash.isEmpty()) it.remove(Keys.TELEGRAM_API_HASH)
            else it[Keys.TELEGRAM_API_HASH] = KeystoreSecretStore.encrypt(cleanHash)
        }
    }

    suspend fun setTelegramAccountSession(
        userId: Long,
        displayName: String,
        username: String,
        phone: String,
        connected: Boolean
    ) {
        context.dataStore.edit {
            it[Keys.TELEGRAM_ACCOUNT_USER_ID] = userId
            it[Keys.TELEGRAM_ACCOUNT_DISPLAY_NAME] = displayName.trim()
            it[Keys.TELEGRAM_ACCOUNT_USERNAME] = username.trim()
            if (phone.isBlank()) it.remove(Keys.TELEGRAM_ACCOUNT_PHONE)
            else it[Keys.TELEGRAM_ACCOUNT_PHONE] = KeystoreSecretStore.encrypt(phone.trim())
            it[Keys.TELEGRAM_ACCOUNT_CONNECTED] = connected
        }
    }

    suspend fun clearTelegramAccountSession() {
        context.dataStore.edit {
            it.remove(Keys.TELEGRAM_ACCOUNT_USER_ID)
            it.remove(Keys.TELEGRAM_ACCOUNT_DISPLAY_NAME)
            it.remove(Keys.TELEGRAM_ACCOUNT_USERNAME)
            it.remove(Keys.TELEGRAM_ACCOUNT_PHONE)
            it[Keys.TELEGRAM_ACCOUNT_CONNECTED] = false
        }
    }

    suspend fun setCloudBackendMode(mode: String) {
        val valid = when (mode) {
            UserSettings.MODE_BOT_API, UserSettings.MODE_ACCOUNT_SAVED, UserSettings.MODE_BOTH -> mode
            else -> UserSettings.MODE_BOT_API
        }
        context.dataStore.edit { it[Keys.CLOUD_BACKEND_MODE] = valid }
    }

    suspend fun setLastSavedMsgSyncAt(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_SAVED_MSG_SYNC_AT] = timestampMs }
    }

    suspend fun setWifiOnlyUpload(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WIFI_ONLY_UPLOAD] = enabled }
    }

    suspend fun setChargingOnlyUpload(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CHARGING_ONLY_UPLOAD] = enabled }
    }

    suspend fun setMobileDataLimitMb(limitMb: Int) {
        context.dataStore.edit { it[Keys.MOBILE_DATA_LIMIT_MB] = limitMb.coerceAtLeast(0) }
    }

    suspend fun recordMobileDataBytesUsed(bytesDelta: Long) {
        if (bytesDelta <= 0L) return
        val today = todayDayKey()
        context.dataStore.edit { prefs ->
            val current = if (prefs[Keys.LAST_MOBILE_DATA_DAY] == today) prefs[Keys.DAILY_MOBILE_BYTES] ?: 0L else 0L
            prefs[Keys.LAST_MOBILE_DATA_DAY] = today
            prefs[Keys.DAILY_MOBILE_BYTES] = current + bytesDelta
        }
    }

    suspend fun setEncryptAllFiles(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ENCRYPT_ALL_FILES] = enabled }
    }

    suspend fun setLastPinnedIndexBackup(messageId: Long, timestampMs: Long) {
        context.dataStore.edit {
            it[Keys.LAST_PINNED_INDEX_MSG_ID] = messageId
            it[Keys.LAST_INDEX_BACKUP_AT] = timestampMs
        }
    }

    suspend fun setAppLanguage(langCode: String) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = langCode }
    }

    suspend fun setCompressPhotosOnUpload(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COMPRESS_PHOTOS] = enabled }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_BACKUP] = enabled }
    }

    suspend fun setAutoSyncTelegramOnOpen(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SYNC_TG] = enabled }
    }

    suspend fun setLastTelegramUpdateId(updateId: Long) {
        context.dataStore.edit { it[Keys.LAST_TG_UPDATE_ID] = updateId }
    }

    suspend fun setLastTelegramSyncAt(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_TG_SYNC_AT] = timestampMs }
    }

    suspend fun addWatchedFolderUri(uriString: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.WATCHED_FOLDER_URIS] ?: emptySet()
            prefs[Keys.WATCHED_FOLDER_URIS] = current + uriString
        }
    }

    suspend fun removeWatchedFolderUri(uriString: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.WATCHED_FOLDER_URIS] ?: emptySet()
            prefs[Keys.WATCHED_FOLDER_URIS] = current - uriString
        }
    }

    suspend fun setAutoUploadWatchedFolders(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_UPLOAD_WATCHED] = enabled }
    }

    suspend fun setLastWatchedFolderScanAt(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_FOLDER_SCAN_AT] = timestampMs }
    }

    suspend fun addSeenWatchedDocKeys(keys: Set<String>) {
        if (keys.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SEEN_WATCHED_DOC_KEYS] ?: emptySet()
            val merged = current + keys
            prefs[Keys.SEEN_WATCHED_DOC_KEYS] = if (merged.size > 5000) merged.toList().takeLast(5000).toSet() else merged
        }
    }

    suspend fun setVaultCredentials(pinHash: String, pinSalt: String) {
        context.dataStore.edit {
            it[Keys.VAULT_PIN_HASH] = KeystoreSecretStore.encrypt(pinHash)
            it[Keys.VAULT_PIN_SALT] = KeystoreSecretStore.encrypt(pinSalt)
        }
    }

    suspend fun clearVaultCredentials() {
        context.dataStore.edit {
            it.remove(Keys.VAULT_PIN_HASH)
            it.remove(Keys.VAULT_PIN_SALT)
        }
    }

    suspend fun setVaultAutoLockSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.VAULT_AUTO_LOCK_SEC] = seconds }
    }

    suspend fun setViewMode(mode: String) {
        context.dataStore.edit { it[Keys.VIEW_MODE] = mode }
    }

    suspend fun setSort(sortBy: String, sortAsc: Boolean) {
        context.dataStore.edit {
            it[Keys.SORT_BY] = sortBy
            it[Keys.SORT_ASC] = sortAsc
        }
    }

    suspend fun setSeeded(seeded: Boolean) {
        context.dataStore.edit { it[Keys.IS_SEEDED] = seeded }
    }

    suspend fun setGalleryColumns(columns: Int) {
        context.dataStore.edit { it[Keys.GALLERY_COLUMNS] = columns.coerceIn(2, 4) }
    }

    suspend fun setSamplePhotosSeededV2(seeded: Boolean) {
        context.dataStore.edit { it[Keys.SAMPLE_PHOTOS_V2] = seeded }
    }

    private fun todayDayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
