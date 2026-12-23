package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentId: String? = null,
    val colorKey: String = "cyan",
    val isStarred: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val isVault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "files")
data class FileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val folderId: String? = null,
    val isStarred: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val isVault: Boolean = false,
    val isEncrypted: Boolean = false,
    val encryptedMeta: String? = null,
    val encryptedMetaIv: String? = null,
    val isSplit: Boolean = false,
    val chunkCount: Int = 1,
    val chunkSizeBytes: Long = 19L * 1024L * 1024L,
    val telegramFileId: String? = null,
    val telegramMessageId: Long? = null,
    val savedMessageId: Long? = null,
    val savedRemoteFileId: String? = null,
    val savedTdFileId: Int? = null,
    val storageMode: String = "LOCAL_FALLBACK",
    val sha256: String = "",
    val caption: String = "",
    val thumbnailTelegramFileId: String? = null,
    val thumbnailLocalPath: String? = null,
    val isVerified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chunks",
    foreignKeys = [
        ForeignKey(
            entity = FileEntity::class,
            parentColumns = ["id"],
            childColumns = ["fileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("fileId")]
)
data class ChunkEntity(
    @PrimaryKey val id: String,
    val fileId: String,
    val chunkIndex: Int,
    val sizeBytes: Long,
    val localPath: String? = null,
    val telegramFileId: String? = null,
    val telegramMessageId: Long? = null,
    val savedMessageId: Long? = null,
    val savedRemoteFileId: String? = null,
    val savedTdFileId: Int? = null,
    val sha256: String = "",
    val isEncrypted: Boolean = false,
    val ivBase64: String? = null,
    val uploadStatus: String = "PENDING",
    val retryCount: Int = 0,
    val lastError: String? = null
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val action: String,
    val detail: String,
    val level: String = "INFO",
    val fileId: String? = null
)
