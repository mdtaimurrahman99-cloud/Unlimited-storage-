package com.example.data.media

import android.content.Context
import android.net.Uri
import com.example.ui.utils.FileCategory
import com.example.ui.utils.resolveDisplayThumbnailFile
import com.example.ui.viewmodel.DisplayFile
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

data class PeopleScanItem(
    val file: DisplayFile,
    val thumbnailFile: File,
    val faceCount: Int
)

enum class PeopleGroupFilter(val label: String) {
    ALL("All people"),
    SOLO("Solo"),
    GROUPS("Groups")
}

/**
 * Offline on-device face detection helper powered by ML Kit Face Detection.
 * Groups images by face presence (Solo vs Group photos) completely locally
 * without uploading biometric data or photos to any server.
 */
object PeopleFaceScanner {

    suspend fun scanImages(
        context: Context,
        files: List<DisplayFile>,
        maxImages: Int = 80,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): List<PeopleScanItem> = withContext(Dispatchers.IO) {
        val chunksDir = File(context.filesDir, "chunks")
        val candidates = files
            .filter { it.category == FileCategory.IMAGE && !it.entity.isEncrypted && !it.entity.isTrashed }
            .mapNotNull { file ->
                val thumb = resolveDisplayThumbnailFile(chunksDir, file.entity) ?: return@mapNotNull null
                file to thumb
            }
            .take(maxImages)

        if (candidates.isEmpty()) {
            onProgress(0, 0)
            return@withContext emptyList()
        }

        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_NONE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .build()

        val detector = FaceDetection.getClient(options)
        val results = mutableListOf<PeopleScanItem>()
        try {
            candidates.forEachIndexed { index, (displayFile, thumbFile) ->
                val count = detectFaceCount(context, thumbFile, detector)
                if (count > 0) {
                    results += PeopleScanItem(
                        file = displayFile,
                        thumbnailFile = thumbFile,
                        faceCount = count
                    )
                }
                onProgress(index + 1, candidates.size)
            }
        } finally {
            runCatching { detector.close() }
        }
        results
    }

    private suspend fun detectFaceCount(
        context: Context,
        imageFile: File,
        detector: com.google.mlkit.vision.face.FaceDetector
    ): Int {
        val inputImage = runCatching {
            InputImage.fromFilePath(context, Uri.fromFile(imageFile))
        }.getOrNull() ?: return 0

        return suspendCancellableCoroutine { cont ->
            detector.process(inputImage)
                .addOnSuccessListener { faces ->
                    if (cont.isActive) cont.resume(faces.size)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(0)
                }
        }
    }
}
