package com.example.data.backup

import com.example.data.crypto.VaultCryptoManager
import com.example.data.local.ChunkEntity
import com.example.data.local.FileEntity
import com.example.data.local.FolderEntity
import org.json.JSONArray
import org.json.JSONObject
import javax.crypto.SecretKey

data class BackupIndexImportResult(
    val foldersImported: Int,
    val filesImported: Int,
    val chunksImported: Int
)

object IndexBackupManager {
    private const val ENVELOPE_SCHEMA = "telefy_encrypted_index_v1"

    fun exportToJson(
        folders: List<FolderEntity>,
        files: List<FileEntity>,
        chunks: List<ChunkEntity>,
        telegramChatId: String
    ): String {
        val root = JSONObject()
        root.put("schema", "telefy_cloud_backup_v3")
        root.put("exportedAt", System.currentTimeMillis())
        root.put("telegramChatId", telegramChatId)

        val folderArr = JSONArray()
        folders.forEach { f ->
            folderArr.put(JSONObject().apply {
                put("id", f.id)
                put("name", f.name)
                put("parentId", f.parentId ?: JSONObject.NULL)
                put("colorKey", f.colorKey)
                put("isStarred", f.isStarred)
                put("isTrashed", f.isTrashed)
                put("trashedAt", f.trashedAt ?: JSONObject.NULL)
                put("isVault", f.isVault)
                put("createdAt", f.createdAt)
                put("updatedAt", f.updatedAt)
            })
        }
        root.put("folders", folderArr)

        val fileArr = JSONArray()
        files.forEach { file ->
            fileArr.put(JSONObject().apply {
                put("id", file.id)
                put("name", file.name)
                put("mimeType", file.mimeType)
                put("sizeBytes", file.sizeBytes)
                put("folderId", file.folderId ?: JSONObject.NULL)
                put("isStarred", file.isStarred)
                put("isArchived", file.isArchived)
                put("isTrashed", file.isTrashed)
                put("trashedAt", file.trashedAt ?: JSONObject.NULL)
                put("isVault", file.isVault)
                put("isEncrypted", file.isEncrypted)
                put("encryptedMeta", file.encryptedMeta ?: JSONObject.NULL)
                put("encryptedMetaIv", file.encryptedMetaIv ?: JSONObject.NULL)
                put("isSplit", file.isSplit)
                put("chunkCount", file.chunkCount)
                put("chunkSizeBytes", file.chunkSizeBytes)
                put("telegramFileId", file.telegramFileId ?: JSONObject.NULL)
                put("telegramMessageId", file.telegramMessageId ?: JSONObject.NULL)
                put("storageMode", file.storageMode)
                put("sha256", file.sha256)
                put("caption", file.caption)
                put("thumbnailTelegramFileId", file.thumbnailTelegramFileId ?: JSONObject.NULL)
                put("thumbnailLocalPath", file.thumbnailLocalPath ?: JSONObject.NULL)
                put("isVerified", file.isVerified)
                put("createdAt", file.createdAt)
                put("updatedAt", file.updatedAt)
            })
        }
        root.put("files", fileArr)

        val chunkArr = JSONArray()
        chunks.forEach { c ->
            chunkArr.put(JSONObject().apply {
                put("id", c.id)
                put("fileId", c.fileId)
                put("chunkIndex", c.chunkIndex)
                put("sizeBytes", c.sizeBytes)
                put("localPath", c.localPath ?: JSONObject.NULL)
                put("telegramFileId", c.telegramFileId ?: JSONObject.NULL)
                put("telegramMessageId", c.telegramMessageId ?: JSONObject.NULL)
                put("sha256", c.sha256)
                put("isEncrypted", c.isEncrypted)
                put("ivBase64", c.ivBase64 ?: JSONObject.NULL)
                put("uploadStatus", c.uploadStatus)
                put("retryCount", c.retryCount)
                put("lastError", c.lastError ?: JSONObject.NULL)
            })
        }
        root.put("chunks", chunkArr)

        return root.toString()
    }

    /**
     * Wraps the raw index JSON into an AES-256-GCM encrypted envelope JSON string.
     */
    fun encryptIndexJson(plainJson: String, key: SecretKey): String {
        val (cipherB64, ivB64) = VaultCryptoManager.encryptString(plainJson, key)
        return JSONObject().apply {
            put("schema", ENVELOPE_SCHEMA)
            put("iv", ivB64)
            put("payload", cipherB64)
            put("createdAt", System.currentTimeMillis())
        }.toString()
    }

    /**
     * Detects whether [rawJson] is an encrypted envelope and decrypts it using [key].
     * Plaintext v1/v3 backup JSON is also supported seamlessly.
     */
    fun unwrapOrDecryptIndexJson(rawJson: String, key: SecretKey?): String {
        val obj = JSONObject(rawJson)
        if (obj.optString("schema") == ENVELOPE_SCHEMA) {
            val activeKey = key ?: throw IllegalStateException("Decryption key required for encrypted index.")
            val iv = obj.getString("iv")
            val payload = obj.getString("payload")
            return VaultCryptoManager.decryptString(payload, iv, activeKey)
        }
        return rawJson
    }

    fun isEncryptedEnvelope(rawJson: String): Boolean {
        return runCatching {
            JSONObject(rawJson).optString("schema") == ENVELOPE_SCHEMA
        }.getOrDefault(false)
    }

    fun parseFromJson(jsonText: String): Triple<List<FolderEntity>, List<FileEntity>, List<ChunkEntity>> {
        val root = JSONObject(jsonText)
        val folders = mutableListOf<FolderEntity>()
        val files = mutableListOf<FileEntity>()
        val chunks = mutableListOf<ChunkEntity>()

        val folderArr = root.optJSONArray("folders") ?: JSONArray()
        for (i in 0 until folderArr.length()) {
            val obj = folderArr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val name = obj.optString("name")
            if (id.isBlank() || name.isBlank()) continue
            folders += FolderEntity(
                id = id,
                name = name,
                parentId = obj.optStringOrNull("parentId"),
                colorKey = obj.optString("colorKey", "cyan"),
                isStarred = obj.optBoolean("isStarred", false),
                isTrashed = obj.optBoolean("isTrashed", false),
                trashedAt = obj.optLongOrNull("trashedAt"),
                isVault = obj.optBoolean("isVault", false),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val fileArr = root.optJSONArray("files") ?: JSONArray()
        for (i in 0 until fileArr.length()) {
            val obj = fileArr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val name = obj.optString("name")
            if (id.isBlank() || name.isBlank()) continue
            files += FileEntity(
                id = id,
                name = name,
                mimeType = obj.optString("mimeType", "application/octet-stream"),
                sizeBytes = obj.optLong("sizeBytes", 0L),
                folderId = obj.optStringOrNull("folderId"),
                isStarred = obj.optBoolean("isStarred", false),
                isArchived = obj.optBoolean("isArchived", false),
                isTrashed = obj.optBoolean("isTrashed", false),
                trashedAt = obj.optLongOrNull("trashedAt"),
                isVault = obj.optBoolean("isVault", false),
                isEncrypted = obj.optBoolean("isEncrypted", false),
                encryptedMeta = obj.optStringOrNull("encryptedMeta"),
                encryptedMetaIv = obj.optStringOrNull("encryptedMetaIv"),
                isSplit = obj.optBoolean("isSplit", false),
                chunkCount = obj.optInt("chunkCount", 1),
                chunkSizeBytes = obj.optLong("chunkSizeBytes", 19L * 1024L * 1024L),
                telegramFileId = obj.optStringOrNull("telegramFileId"),
                telegramMessageId = obj.optLongOrNull("telegramMessageId"),
                storageMode = obj.optString("storageMode", "LOCAL_FALLBACK"),
                sha256 = obj.optString("sha256", ""),
                caption = obj.optString("caption", ""),
                thumbnailTelegramFileId = obj.optStringOrNull("thumbnailTelegramFileId"),
                thumbnailLocalPath = obj.optStringOrNull("thumbnailLocalPath"),
                isVerified = obj.optBoolean("isVerified", false),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val chunkArr = root.optJSONArray("chunks") ?: JSONArray()
        for (i in 0 until chunkArr.length()) {
            val obj = chunkArr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val fileId = obj.optString("fileId")
            if (id.isBlank() || fileId.isBlank()) continue
            val tgId = obj.optStringOrNull("telegramFileId")
            chunks += ChunkEntity(
                id = id,
                fileId = fileId,
                chunkIndex = obj.optInt("chunkIndex", 0),
                sizeBytes = obj.optLong("sizeBytes", 0L),
                localPath = obj.optStringOrNull("localPath"),
                telegramFileId = tgId,
                telegramMessageId = obj.optLongOrNull("telegramMessageId"),
                sha256 = obj.optString("sha256", ""),
                isEncrypted = obj.optBoolean("isEncrypted", false),
                ivBase64 = obj.optStringOrNull("ivBase64"),
                uploadStatus = obj.optString("uploadStatus", if (!tgId.isNullOrBlank()) "COMPLETED" else "PENDING"),
                retryCount = obj.optInt("retryCount", 0),
                lastError = obj.optStringOrNull("lastError")
            )
        }

        return Triple(folders, files, chunks)
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (isNull(key)) return null
        val value = optString(key, "")
        return value.takeIf { it.isNotEmpty() }
    }

    private fun JSONObject.optLongOrNull(key: String): Long? {
        if (isNull(key)) return null
        return optLong(key)
    }
}
