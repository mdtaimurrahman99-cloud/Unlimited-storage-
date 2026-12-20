package com.example.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

data class ScannedMediaDoc(
    val uri: Uri,
    val documentId: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val treeUriString: String
) {
    /** Stable key to prevent re-importing the same file on repeated scans. */
    val dedupKey: String
        get() = "$treeUriString|$documentId|$sizeBytes|$lastModifiedMs"
}

object FolderWatcher {

    private val SUPPORTED_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp",
        "mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v"
    )

    fun extractFolderDisplayName(treeUriString: String): String {
        return try {
            val uri = Uri.parse(treeUriString)
            val docId = DocumentsContract.getTreeDocumentId(uri)
            val pathPart = docId.substringAfter(":", docId)
            pathPart.trim('/').ifBlank { docId }
        } catch (_: Exception) {
            treeUriString.substringAfterLast("/").ifBlank { "Selected Folder" }
        }
    }

    /**
     * Recursively scans a persisted SAF tree URI (granted via OpenDocumentTree)
     * and returns all photo and video files inside it, newest first.
     */
    fun scanTreeForMedia(
        context: Context,
        treeUriString: String,
        maxDepth: Int = 3
    ): List<ScannedMediaDoc> {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return emptyList()
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return emptyList()

        val results = mutableListOf<ScannedMediaDoc>()
        scanDirectoryRecursive(
            context = context,
            treeUri = treeUri,
            treeUriString = treeUriString,
            parentDocId = rootDocId,
            depth = 0,
            maxDepth = maxDepth,
            out = results
        )
        return results.sortedByDescending { it.lastModifiedMs }
    }

    private fun scanDirectoryRecursive(
        context: Context,
        treeUri: Uri,
        treeUriString: String,
        parentDocId: String,
        depth: Int,
        maxDepth: Int,
        out: MutableList<ScannedMediaDoc>
    ) {
        if (depth > maxDepth) return
        val childrenUri = try {
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        } catch (_: Exception) {
            return
        }

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        try {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "media" else "media"
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else System.currentTimeMillis()

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        // Skip hidden/trash directories
                        if (!name.startsWith(".")) {
                            scanDirectoryRecursive(
                                context = context,
                                treeUri = treeUri,
                                treeUriString = treeUriString,
                                parentDocId = docId,
                                depth = depth + 1,
                                maxDepth = maxDepth,
                                out = out
                            )
                        }
                    } else if (isSupportedMedia(mime, name) && size > 0L && !name.startsWith(".trashed")) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val resolvedMime = when {
                            mime.startsWith("image/") || mime.startsWith("video/") -> mime
                            name.substringAfterLast(".", "").lowercase() in setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v") -> "video/mp4"
                            else -> "image/jpeg"
                        }
                        out += ScannedMediaDoc(
                            uri = docUri,
                            documentId = docId,
                            displayName = name,
                            mimeType = resolvedMime,
                            sizeBytes = size,
                            lastModifiedMs = modified,
                            treeUriString = treeUriString
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Permission revoked or directory unreadable — skip safely
        }
    }

    private fun isSupportedMedia(mimeType: String, displayName: String): Boolean {
        if (mimeType.startsWith("image/") || mimeType.startsWith("video/")) return true
        val ext = displayName.substringAfterLast(".", "").lowercase()
        return ext in SUPPORTED_EXTENSIONS
    }
}
