package com.example.data.backup

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ZipExtractResult(
    val extractedFiles: List<File>,
    val skippedEntries: Int
)

/**
 * Streaming ZIP archive utility with Zip Slip canonical-path protection
 * and entry-count / uncompressed-size caps to prevent zip bombs.
 */
object ZipArchiveManager {
    private const val BUFFER_SIZE = 64 * 1024
    const val DEFAULT_MAX_ENTRIES = 1_000
    const val DEFAULT_MAX_TOTAL_BYTES = 500L * 1024L * 1024L // 500 MB cap

    fun compressFilesToZip(
        entries: List<Pair<String, File>>,
        outputStream: OutputStream
    ): Int {
        val usedNames = mutableSetOf<String>()
        val buffer = ByteArray(BUFFER_SIZE)
        var writtenCount = 0

        ZipOutputStream(BufferedOutputStream(outputStream, BUFFER_SIZE)).use { zos ->
            entries.forEach { (rawName, file) ->
                if (!file.exists() || !file.isFile) return@forEach
                val safeName = uniqueSafeEntryName(rawName, usedNames)
                val entry = ZipEntry(safeName)
                entry.time = file.lastModified()
                zos.putNextEntry(entry)
                FileInputStream(file).use { fis ->
                    while (true) {
                        val read = fis.read(buffer)
                        if (read <= 0) break
                        zos.write(buffer, 0, read)
                    }
                }
                zos.closeEntry()
                writtenCount++
            }
            zos.finish()
        }
        return writtenCount
    }

    fun extractZipToDirectory(
        inputStream: InputStream,
        destDir: File,
        maxEntries: Int = DEFAULT_MAX_ENTRIES,
        maxTotalBytes: Long = DEFAULT_MAX_TOTAL_BYTES
    ): ZipExtractResult {
        if (!destDir.exists()) destDir.mkdirs()
        val canonicalDestPrefix = destDir.canonicalPath + File.separator
        val extracted = mutableListOf<File>()
        var skipped = 0
        var entryCount = 0
        var totalBytesWritten = 0L
        val buffer = ByteArray(BUFFER_SIZE)

        ZipInputStream(BufferedInputStream(inputStream, BUFFER_SIZE)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                entryCount++
                if (entryCount > maxEntries) {
                    zis.closeEntry()
                    throw SecurityException("ZIP archive exceeds maximum entry limit ($maxEntries).")
                }

                val outFile = File(destDir, entry.name)
                val canonicalTarget = outFile.canonicalPath
                // Strict Zip Slip validation
                if (!canonicalTarget.startsWith(canonicalDestPrefix)) {
                    skipped++
                    zis.closeEntry()
                    throw SecurityException("Blocked unsafe ZIP entry path: ${entry.name}")
                }

                if (entry.isDirectory) {
                    outFile.mkdirs()
                    zis.closeEntry()
                    continue
                }

                outFile.parentFile?.mkdirs()
                FileOutputStream(outFile).use { fos ->
                    while (true) {
                        val read = zis.read(buffer)
                        if (read <= 0) break
                        totalBytesWritten += read
                        if (totalBytesWritten > maxTotalBytes) {
                            throw SecurityException("ZIP archive exceeds maximum uncompressed size limit.")
                        }
                        fos.write(buffer, 0, read)
                    }
                }
                extracted += outFile
                zis.closeEntry()
            }
        }
        return ZipExtractResult(extractedFiles = extracted, skippedEntries = skipped)
    }

    private fun uniqueSafeEntryName(rawName: String, usedNames: MutableSet<String>): String {
        val cleaned = rawName
            .replace('\\', '/')
            .substringAfterLast('/')
            .trim()
            .ifBlank { "file.bin" }
        if (usedNames.add(cleaned)) return cleaned
        val dotIdx = cleaned.lastIndexOf('.')
        val base = if (dotIdx > 0) cleaned.substring(0, dotIdx) else cleaned
        val ext = if (dotIdx > 0) cleaned.substring(dotIdx) else ""
        var counter = 2
        while (true) {
            val candidate = "${base}_$counter$ext"
            if (usedNames.add(candidate)) return candidate
            counter++
        }
    }
}
