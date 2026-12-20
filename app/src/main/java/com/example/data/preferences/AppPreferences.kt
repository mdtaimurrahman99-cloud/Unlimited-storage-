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
    val chunkSizeMb: Int = 19,
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val customBotApiUrl: String = "",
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
    val viewMode: String = "GRID",
    val galleryColumns: Int = 3,
    val sortBy: String = "DATE",
    val sortAsc: Boolean = false,
    val isSeeded: Boolean = false,
    val samplePhotosSeededV2: Boolean = false
) {
    val isTelegramConfigured: Boolean
        get() = telegramBotToken.isNotBlank() && telegramChatId.isNotBlank()

    val isVaultConfigured: Boolean
        get() = !vaultPinHash.isNullOrBlank() && !vaultPinSalt.isNullOrBlank()
}

class AppPreferences(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val CHUNK_SIZE_MB = intPreferencesKey("chunk_size_mb")
        val TELEGRAM_TOKEN = stringPreferencesKey("telegram_bot_token")
        val TELEGRAM_CHAT_ID = stringPreferencesKey("telegram_chat_id")
        val CUSTOM_BOT_API_URL = stringPreferencesKey("custom_bot_api_url")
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

        UserSettings(
            isDarkTheme = prefs[Keys.DARK_THEME] ?: false,
            chunkSizeMb = (prefs[Keys.CHUNK_SIZE_MB] ?: 19).coerceAtLeast(1),
            telegramBotToken = KeystoreSecretStore.decrypt(prefs[Keys.TELEGRAM_TOKEN]),
            telegramChatId = KeystoreSecretStore.decrypt(prefs[Keys.TELEGRAM_CHAT_ID]),
            customBotApiUrl = KeystoreSecretStore.decrypt(prefs[Keys.CUSTOM_BOT_API_URL]),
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
            viewMode = prefs[Keys.VIEW_MODE] ?: "GRID",
            galleryColumns = prefs[Keys.GALLERY_COLUMNS] ?: 3,
            sortBy = prefs[Keys.SORT_BY] ?: "DATE",
            sortAsc = prefs[Keys.SORT_ASC] ?: false,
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
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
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
