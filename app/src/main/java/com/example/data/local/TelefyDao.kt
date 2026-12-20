package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TelefyDao {

    // Folders
    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE ASC")
    fun observeAllFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getAllFoldersOnce(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolders(folders: List<FolderEntity>)

    @Update
    suspend fun updateFolder(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteFolderById(folderId: String)

    // Files
    @Query("SELECT * FROM files ORDER BY createdAt DESC")
    fun observeAllFiles(): Flow<List<FileEntity>>

    @Query("SELECT * FROM files")
    suspend fun getAllFilesOnce(): List<FileEntity>

    @Query("SELECT * FROM files WHERE id = :fileId LIMIT 1")
    suspend fun getFileById(fileId: String): FileEntity?

    @Query("SELECT * FROM files WHERE sha256 = :sha256 AND isTrashed = 0 LIMIT 1")
    suspend fun getFileBySha256(sha256: String): FileEntity?

    @Query("SELECT * FROM files WHERE isVerified = 1 AND isTrashed = 0 AND telegramFileId IS NOT NULL AND telegramFileId != ''")
    suspend fun getVerifiedUploadedFiles(): List<FileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFile(file: FileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFiles(files: List<FileEntity>)

    @Query("DELETE FROM files WHERE id = :fileId")
    suspend fun deleteFileById(fileId: String)

    // Chunks
    @Query("SELECT * FROM chunks WHERE fileId = :fileId ORDER BY chunkIndex ASC")
    suspend fun getChunksForFile(fileId: String): List<ChunkEntity>

    @Query("SELECT * FROM chunks ORDER BY fileId, chunkIndex ASC")
    fun observeAllChunks(): Flow<List<ChunkEntity>>

    @Query("SELECT * FROM chunks ORDER BY fileId, chunkIndex ASC")
    suspend fun getAllChunksOnce(): List<ChunkEntity>

    @Query("SELECT * FROM chunks WHERE uploadStatus != 'COMPLETED' ORDER BY fileId, chunkIndex ASC")
    suspend fun getPendingChunks(): List<ChunkEntity>

    @Query("UPDATE chunks SET uploadStatus = :status, retryCount = :retryCount, lastError = :lastError, telegramFileId = :tgFileId, telegramMessageId = :tgMessageId WHERE id = :chunkId")
    suspend fun updateChunkUploadState(
        chunkId: String,
        status: String,
        retryCount: Int,
        lastError: String?,
        tgFileId: String?,
        tgMessageId: Long?
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChunks(chunks: List<ChunkEntity>)

    @Query("DELETE FROM chunks WHERE fileId = :fileId")
    suspend fun deleteChunksForFile(fileId: String)

    // Activity Logs
    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeActivityLogs(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC LIMIT 2000")
    suspend fun getAllActivityLogsOnce(): List<ActivityLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ActivityLogEntity)

    @Query("DELETE FROM activity_logs")
    suspend fun clearLogs()
}
