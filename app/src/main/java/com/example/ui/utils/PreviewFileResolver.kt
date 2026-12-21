package com.example.ui.utils

import com.example.data.local.FileEntity
import java.io.File

/**
 * Resolves the best local image file for instant grid/card thumbnails.
 * Checks the cached thumbnail file first (so restored cloud-only photos, freed-up
 * files, and encrypt-all files preview immediately), then falls back to the
 * unencrypted single-chunk local image file.
 */
fun resolveDisplayThumbnailFile(
    chunksBaseDir: File,
    entity: FileEntity
): File? {
    val thumb = entity.thumbnailLocalPath?.let { File(it) }
    if (thumb != null && thumb.exists() && thumb.length() > 0L) {
        return thumb
    }
    if (!entity.isSplit && !entity.isEncrypted && entity.mimeType.startsWith("image/", ignoreCase = true)) {
        val raw = File(chunksBaseDir, "${entity.id}/part_000.bin")
        if (raw.exists() && raw.length() > 0L) return raw
    }
    return null
}
