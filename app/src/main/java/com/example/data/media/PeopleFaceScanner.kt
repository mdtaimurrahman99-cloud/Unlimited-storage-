package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import com.example.data.local.DeviceMediaItem
import com.example.data.local.DeviceMediaPermissionState
import com.example.data.local.DeviceMediaStoreLoader
import com.example.ui.utils.FileCategory
import com.example.ui.utils.resolveDisplayThumbnailFile
import com.example.ui.viewmodel.DisplayFile
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

data class PersonMediaRef(
    val id: String,
    val label: String,
    val thumbnailUri: Uri,
    val faceCount: Int,
    val libraryFile: DisplayFile? = null,
    val deviceMedia: DeviceMediaItem? = null
)

data class FaceObservation(
    val id: String,
    val mediaRef: PersonMediaRef,
    val featureVector: FloatArray,
    val avatarFile: File
)

data class PersonCluster(
    val id: String,
    val defaultLabel: String,
    val avatarFile: File,
    val items: List<PersonMediaRef>
)

data class FaceScanResult(
    val clusters: List<PersonCluster>,
    val soloItems: List<PersonMediaRef>,
    val groupItems: List<PersonMediaRef>,
    val scannedCount: Int,
    val totalFacesDetected: Int
)

object PeopleFaceScanner {

    private const val PREFS_NAME = "telefy_people_names"
    private const val MAX_DEVICE_PHOTOS = 90
    private const val MAX_LIBRARY_PHOTOS = 90
    private const val DEFAULT_SIMILARITY_THRESHOLD = 0.78f

    fun loadCustomNames(context: Context): Map<String, String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()
    }

    fun saveCustomName(context: Context, clusterId: String, name: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            prefs.edit().remove(clusterId).apply()
        } else {
            prefs.edit().putString(clusterId, trimmed).apply()
        }
    }

    /**
     * Pure cosine similarity between two equal-length feature vectors.
     */
    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.isEmpty() || a.size != b.size) return 0f
        var dot = 0f
        var normA = 0f
        var normB = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom <= 1e-6f) 0f else (dot / denom).coerceIn(-1f, 1f)
    }

    /**
     * Greedy centroid clustering completely offline on-device.
     */
    fun clusterObservations(
        observations: List<FaceObservation>,
        similarityThreshold: Float = DEFAULT_SIMILARITY_THRESHOLD
    ): List<PersonCluster> {
        if (observations.isEmpty()) return emptyList()

        data class MutableCluster(
            val centroid: FloatArray,
            val count: Int,
            val avatar: File,
            val refs: MutableMap<String, PersonMediaRef>
        )

        val buckets = mutableListOf<MutableCluster>()
        for (obs in observations) {
            var bestIdx = -1
            var bestSim = -1f
            for (i in buckets.indices) {
                val sim = cosineSimilarity(obs.featureVector, buckets[i].centroid)
                if (sim > bestSim) {
                    bestSim = sim
                    bestIdx = i
                }
            }
            if (bestIdx >= 0 && bestSim >= similarityThreshold) {
                val target = buckets[bestIdx]
                val nextCount = target.count + 1
                for (j in target.centroid.indices) {
                    target.centroid[j] = ((target.centroid[j] * target.count) + obs.featureVector[j]) / nextCount
                }
                target.refs[obs.mediaRef.id] = obs.mediaRef
                buckets[bestIdx] = target.copy(count = nextCount)
            } else {
                buckets += MutableCluster(
                    centroid = obs.featureVector.copyOf(),
                    count = 1,
                    avatar = obs.avatarFile,
                    refs = linkedMapOf(obs.mediaRef.id to obs.mediaRef)
                )
            }
        }

        return buckets
            .sortedByDescending { it.refs.size }
            .mapIndexed { idx, bucket ->
                PersonCluster(
                    id = "person_${idx + 1}_${bucket.avatar.nameWithoutExtension.take(10)}",
                    defaultLabel = "Person ${idx + 1}",
                    avatarFile = bucket.avatar,
                    items = bucket.refs.values.toList()
                )
            }
    }

    suspend fun scanFacesAndGroup(
        context: Context,
        libraryFiles: List<DisplayFile>,
        onProgress: (done: Int, total: Int) -> Unit
    ): FaceScanResult = withContext(Dispatchers.Default) {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .setMinFaceSize(0.08f)
            .build()

        val detector = FaceDetection.getClient(options)
        val avatarDir = File(context.cacheDir, "people_faces").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val chunksBaseDir = File(context.filesDir, "chunks")

        val targets = mutableListOf<Pair<PersonMediaRef, suspend () -> Bitmap?>>()

        // 1. Add cloud/library images
        libraryFiles
            .filter { it.category == FileCategory.IMAGE }
            .take(MAX_LIBRARY_PHOTOS)
            .forEach { df ->
                val thumb = resolveDisplayThumbnailFile(chunksBaseDir, df.entity)
                    ?: File(chunksBaseDir, "${df.entity.id}/part_000.bin").takeIf { it.exists() }
                if (thumb != null) {
                    val ref = PersonMediaRef(
                        id = "lib_${df.entity.id}",
                        label = df.displayName,
                        thumbnailUri = Uri.fromFile(thumb),
                        faceCount = 0,
                        libraryFile = df
                    )
                    targets += ref to { decodeSampledBitmap(thumb) }
                }
            }

        // 2. Add device MediaStore photos if granted
        if (DeviceMediaStoreLoader.permissionState(context) != DeviceMediaPermissionState.DENIED) {
            val devicePhotos = DeviceMediaStoreLoader.loadDeviceMedia(context, sortAsc = false)
                .filter { !it.isVideo }
                .take(MAX_DEVICE_PHOTOS)
            devicePhotos.forEach { dm ->
                val ref = PersonMediaRef(
                    id = "dev_${dm.id}",
                    label = dm.name,
                    thumbnailUri = dm.uri,
                    faceCount = 0,
                    deviceMedia = dm
                )
                targets += ref to { decodeSampledBitmapFromUri(context, dm.uri) }
            }
        }

        val observations = mutableListOf<FaceObservation>()
        val soloItems = mutableListOf<PersonMediaRef>()
        val groupItems = mutableListOf<PersonMediaRef>()
        var totalFaces = 0

        try {
            val total = targets.size
            targets.forEachIndexed { idx, (rawRef, bitmapLoader) ->
                val bmp = runCatching { bitmapLoader() }.getOrNull()
                if (bmp != null) {
                    val image = InputImage.fromBitmap(bmp, 0)
                    val faces = runCatching {
                        suspendCancellableCoroutine<List<Face>> { cont ->
                            detector.process(image)
                                .addOnSuccessListener { result ->
                                    if (cont.isActive) cont.resume(result)
                                }
                                .addOnFailureListener {
                                    if (cont.isActive) cont.resume(emptyList())
                                }
                        }
                    }.getOrDefault(emptyList())

                    if (faces.isNotEmpty()) {
                        totalFaces += faces.size
                        val updatedRef = rawRef.copy(faceCount = faces.size)
                        if (faces.size == 1) soloItems += updatedRef else groupItems += updatedRef

                        faces.forEachIndexed { fIdx, face ->
                            val crop = cropFaceBitmap(bmp, face.boundingBox, paddingFraction = 0.22f)
                            if (crop != null) {
                                val avatarFile = File(avatarDir, "${rawRef.id}_f$fIdx.jpg")
                                saveJpeg(crop, avatarFile)
                                val vector = buildFaceFeatureVector(face, crop)
                                observations += FaceObservation(
                                    id = "${rawRef.id}_f$fIdx",
                                    mediaRef = updatedRef,
                                    featureVector = vector,
                                    avatarFile = avatarFile
                                )
                            }
                        }
                    }
                    bmp.recycle()
                }
                withContext(Dispatchers.Main) {
                    onProgress(idx + 1, total)
                }
            }
        } finally {
            detector.close()
        }

        val clusters = clusterObservations(observations)
        FaceScanResult(
            clusters = clusters,
            soloItems = soloItems,
            groupItems = groupItems,
            scannedCount = targets.size,
            totalFacesDetected = totalFaces
        )
    }

    private fun cropFaceBitmap(source: Bitmap, box: Rect, paddingFraction: Float): Bitmap? {
        return runCatching {
            val padX = (box.width() * paddingFraction).toInt()
            val padY = (box.height() * paddingFraction).toInt()
            val left = (box.left - padX).coerceIn(0, source.width - 1)
            val top = (box.top - padY).coerceIn(0, source.height - 1)
            val right = (box.right + padX).coerceIn(left + 1, source.width)
            val bottom = (box.bottom + padY).coerceIn(top + 1, source.height)
            val rawCrop = Bitmap.createBitmap(source, left, top, right - left, bottom - top)
            val scaled = Bitmap.createScaledBitmap(rawCrop, 96, 96, true)
            if (scaled !== rawCrop) rawCrop.recycle()
            scaled
        }.getOrNull()
    }

    private fun saveJpeg(bitmap: Bitmap, dest: File) {
        runCatching {
            FileOutputStream(dest).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
        }
    }

    /**
     * Builds an offline normalized visual signature combining:
     * 1) Facial landmark geometry ratios (normalized to bounding box size)
     * 2) 8x8 zero-mean grayscale inner-face luminance structure
     * 3) Coarse RGB color balance histogram of the cropped face
     */
    private fun buildFaceFeatureVector(face: Face, crop: Bitmap): FloatArray {
        val values = ArrayList<Float>(82)
        val w = face.boundingBox.width().toFloat().coerceAtLeast(1f)
        val h = face.boundingBox.height().toFloat().coerceAtLeast(1f)

        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        val nose = face.getLandmark(FaceLandmark.NOSE_BASE)?.position
        val mouthL = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position
        val mouthR = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position

        // Geometry ratios (weighted gently for pose invariance)
        val geomWeight = 1.4f
        values += (w / h).coerceIn(0.4f, 2f) * geomWeight
        val eyeDist = if (leftEye != null && rightEye != null) {
            hypot((rightEye.x - leftEye.x).toDouble(), (rightEye.y - leftEye.y).toDouble()).toFloat() / w
        } else 0.4f
        values += eyeDist * geomWeight

        val eyeToNose = if (leftEye != null && rightEye != null && nose != null) {
            val midEyeY = (leftEye.y + rightEye.y) / 2f
            abs(nose.y - midEyeY) / h
        } else 0.25f
        values += eyeToNose * geomWeight

        val mouthWidth = if (mouthL != null && mouthR != null) {
            hypot((mouthR.x - mouthL.x).toDouble(), (mouthR.y - mouthL.y).toDouble()).toFloat() / w
        } else 0.35f
        values += mouthWidth * geomWeight

        val noseToMouth = if (nose != null && mouthL != null && mouthR != null) {
            val midMouthY = (mouthL.y + mouthR.y) / 2f
            abs(midMouthY - nose.y) / h
        } else 0.18f
        values += noseToMouth * geomWeight

        // 8x8 grayscale luminance pattern (inner 70% of crop to reduce background bleed)
        val small = Bitmap.createScaledBitmap(crop, 8, 8, true)
        val lumas = FloatArray(64)
        var sumLuma = 0f
        var rSum = 0f
        var gSum = 0f
        var bSum = 0f
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val px = small.getPixel(x, y)
                val r = ((px shr 16) and 0xFF) / 255f
                val g = ((px shr 8) and 0xFF) / 255f
                val b = (px and 0xFF) / 255f
                val l = 0.299f * r + 0.587f * g + 0.114f * b
                lumas[y * 8 + x] = l
                sumLuma += l
                rSum += r
                gSum += g
                bSum += b
            }
        }
        small.recycle()
        val meanLuma = sumLuma / 64f
        var lumaVar = 0f
        for (v in lumas) {
            val d = v - meanLuma
            lumaVar += d * d
        }
        val lumaStd = sqrt(lumaVar / 64f).coerceAtLeast(0.05f)
        for (v in lumas) {
            values += ((v - meanLuma) / lumaStd) * 0.22f
        }

        // Normalized RGB tone ratios (weak weight so lighting changes don't break clustering)
        val rgbSum = (rSum + gSum + bSum).coerceAtLeast(1e-4f)
        values += (rSum / rgbSum) * 0.9f
        values += (gSum / rgbSum) * 0.9f
        values += (bSum / rgbSum) * 0.9f

        val vec = FloatArray(values.size) { values[it] }
        var norm = 0f
        for (v in vec) norm += v * v
        val mag = sqrt(norm).coerceAtLeast(1e-6f)
        for (i in vec.indices) vec[i] /= mag
        return vec
    }

    private fun decodeSampledBitmap(file: File, maxDim: Int = 640): Bitmap? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sample = 1
            while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
        }.getOrNull()
    }

    private fun decodeSampledBitmapFromUri(context: Context, uri: Uri, maxDim: Int = 640): Bitmap? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            var sample = 1
            while (boundsOpts.outWidth / sample > maxDim || boundsOpts.outHeight / sample > maxDim) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }.getOrNull()
    }
}
