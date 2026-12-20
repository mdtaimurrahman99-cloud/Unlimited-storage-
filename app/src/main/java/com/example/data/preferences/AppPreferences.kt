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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "telefy_prefs")

data class UserSettings(
    val isDarkTheme: Boolean = false,
    val chunkSizeMb: Int = 20,
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val telegramCountryCode: String = "+880",
    val telegramPhoneNumber: String = "",
    val telegramApiId: String = "",
    val telegramApiHash: String = "",
    val telegramStorageTarget: String = "Saved Messages",
    val telegramAccountName: String = "",
    val telegramSessionConnected: Boolean = false,
    val compressPhotosOnUpload: Boolean = false,
    val autoBackupEnabled: Boolean = false,
    val autoSyncTelegramOnOpen: Boolean = true,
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

    val formattedTelegramPhone: String
        get() = listOf(telegramCountryCode.trim(), telegramPhoneNumber.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
}

class AppPreferences(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val CHUNK_SIZE_MB = intPreferencesKey("chunk_size_mb")
        val TELEGRAM_TOKEN = stringPreferencesKey("telegram_bot_token")
        val TELEGRAM_CHAT_ID = stringPreferencesKey("telegram_chat_id")
        val TG_COUNTRY_CODE = stringPreferencesKey("tg_country_code")
        val TG_PHONE_NUMBER = stringPreferencesKey("tg_phone_number")
        val TG_API_ID = stringPreferencesKey("tg_api_id")
        val TG_API_HASH = stringPreferencesKey("tg_api_hash")
        val TG_STORAGE_TARGET = stringPreferencesKey("tg_storage_target")
        val TG_ACCOUNT_NAME = stringPreferencesKey("tg_account_name")
        val TG_SESSION_CONNECTED = booleanPreferencesKey("tg_session_connected")
        val COMPRESS_PHOTOS = booleanPreferencesKey("compress_photos")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_SYNC_TG = booleanPreferencesKey("auto_sync_tg_on_open")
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
        UserSettings(
            isDarkTheme = prefs[Keys.DARK_THEME] ?: false,
            chunkSizeMb = prefs[Keys.CHUNK_SIZE_MB] ?: 20,
            telegramBotToken = prefs[Keys.TELEGRAM_TOKEN] ?: "",
            telegramChatId = prefs[Keys.TELEGRAM_CHAT_ID] ?: "",
            telegramCountryCode = prefs[Keys.TG_COUNTRY_CODE] ?: "+880",
            telegramPhoneNumber = prefs[Keys.TG_PHONE_NUMBER] ?: "",
            telegramApiId = prefs[Keys.TG_API_ID] ?: "",
            telegramApiHash = prefs[Keys.TG_API_HASH] ?: "",
            telegramStorageTarget = prefs[Keys.TG_STORAGE_TARGET] ?: "Saved Messages",
            telegramAccountName = prefs[Keys.TG_ACCOUNT_NAME] ?: "",
            telegramSessionConnected = prefs[Keys.TG_SESSION_CONNECTED] ?: false,
            compressPhotosOnUpload = prefs[Keys.COMPRESS_PHOTOS] ?: false,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP] ?: false,
            autoSyncTelegramOnOpen = prefs[Keys.AUTO_SYNC_TG] ?: true,
            lastTelegramUpdateId = prefs[Keys.LAST_TG_UPDATE_ID] ?: 0L,
            lastTelegramSyncAt = prefs[Keys.LAST_TG_SYNC_AT] ?: 0L,
            watchedFolderUris = prefs[Keys.WATCHED_FOLDER_URIS] ?: emptySet(),
            autoUploadWatchedFolders = prefs[Keys.AUTO_UPLOAD_WATCHED] ?: true,
            lastWatchedFolderScanAt = prefs[Keys.LAST_FOLDER_SCAN_AT] ?: 0L,
            seenWatchedDocKeys = prefs[Keys.SEEN_WATCHED_DOC_KEYS] ?: emptySet(),
            vaultPinHash = prefs[Keys.VAULT_PIN_HASH],
            vaultPinSalt = prefs[Keys.VAULT_PIN_SALT],
            vaultAutoLockSeconds = prefs[Keys.VAULT_AUTO_LOCK_SEC] ?: 60,
            viewMode = prefs[Keys.VIEW_MODE] ?: "GRID",
            galleryColumns = prefs[Keys.GALLERY_COLUMNS] ?: 3,
            sortBy = prefs[Keys.SORT_BY] ?: "DATE",
            sortAsc = prefs[Keys.SORT_ASC] ?: false,
            isSeeded = prefs[Keys.IS_SEEDED] ?: false,
            samplePhotosSeededV2 = prefs[Keys.SAMPLE_PHOTOS_V2] ?: false
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setChunkSizeMb(sizeMb: Int) {
        context.dataStore.edit { it[Keys.CHUNK_SIZE_MB] = sizeMb }
    }

    suspend fun setTelegramCredentials(token: String, chatId: String) {
        context.dataStore.edit {
            it[Keys.TELEGRAM_TOKEN] = token.trim()
            it[Keys.TELEGRAM_CHAT_ID] = chatId.trim()
        }
    }

    suspend fun saveTelegramPhoneSession(
        countryCode: String,
        phoneNumber: String,
        apiId: String,
        apiHash: String,
        storageTarget: String,
        accountName: String
    ) {
        context.dataStore.edit {
            it[Keys.TG_COUNTRY_CODE] = countryCode.trim()
            it[Keys.TG_PHONE_NUMBER] = phoneNumber.trim()
            it[Keys.TG_API_ID] = apiId.trim()
            it[Keys.TG_API_HASH] = apiHash.trim()
            it[Keys.TG_STORAGE_TARGET] = storageTarget.trim().ifBlank { "Saved Messages" }
            it[Keys.TG_ACCOUNT_NAME] = accountName.trim().ifBlank { "Telegram User" }
            it[Keys.TG_SESSION_CONNECTED] = true
        }
    }

    suspend fun setTelegramStorageTarget(storageTarget: String) {
        context.dataStore.edit {
            it[Keys.TG_STORAGE_TARGET] = storageTarget
        }
    }

    suspend fun clearTelegramPhoneSession() {
        context.dataStore.edit {
            it[Keys.TG_SESSION_CONNECTED] = false
            it.remove(Keys.TG_ACCOUNT_NAME)
        }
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
            // Cap at 5000 most recent keys to keep DataStore compact
            val merged = (current + keys)
            prefs[Keys.SEEN_WATCHED_DOC_KEYS] = if (merged.size > 5000) merged.toList().takeLast(5000).toSet() else merged
        }
    }

    suspend fun setVaultCredentials(pinHash: String, pinSalt: String) {
        context.dataStore.edit {
            it[Keys.VAULT_PIN_HASH] = pinHash
            it[Keys.VAULT_PIN_SALT] = pinSalt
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
}
