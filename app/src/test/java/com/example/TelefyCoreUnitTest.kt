package com.example

import com.example.data.backup.IndexBackupManager
import com.example.data.backup.ZipArchiveManager
import com.example.data.crypto.VaultCryptoManager
import com.example.data.local.ChunkEntity
import com.example.data.local.DeviceFileItem
import com.example.data.local.DeviceStorageBrowser
import com.example.data.local.FileEntity
import com.example.data.local.FolderEntity
import com.example.data.media.FaceObservation
import com.example.data.media.PeopleFaceScanner
import com.example.data.media.PersonMediaRef
import com.example.data.preferences.UserSettings
import com.example.data.telegram.TelegramBotClient
import com.example.data.telegram.TelegramBuildCredentials
import com.example.data.worker.UploadActionReceiver
import com.example.ui.screens.AudioRepeatMode
import com.example.ui.screens.computeNextTrackIndex
import com.example.ui.screens.computePrevTrackIndex
import com.example.ui.screens.formatE164Phone
import com.example.ui.screens.formatPlayerMs
import com.example.ui.screens.formatSpeedLabel
import com.example.ui.screens.inferPlaybackMimeType
import com.example.ui.screens.isValidLocalPhone
import com.example.ui.utils.FileCategory
import com.example.ui.utils.Formatters
import android.net.Uri
import java.io.ByteArrayInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.Random
import java.util.concurrent.TimeUnit
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TelefyCoreUnitTest {

    private lateinit var tempDir: File
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("telefy_unit_test").toFile()
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        tempDir.deleteRecursively()
    }

    private fun generateAesKey(): SecretKey {
        val gen = KeyGenerator.getInstance("AES")
        gen.init(256)
        return gen.generateKey()
    }

    private fun splitFileIntoChunks(source: File, chunkSizeBytes: Int, outDir: File): List<File> {
        outDir.mkdirs()
        val parts = mutableListOf<File>()
        val buffer = ByteArray(16 * 1024)
        var partIndex = 0
        FileInputStream(source).use { input ->
            var remainingInChunk = chunkSizeBytes
            var partFile = File(outDir, "part_%03d.bin".format(partIndex))
            var partOut = FileOutputStream(partFile)
            var wroteAny = false
            try {
                while (true) {
                    val toRead = minOf(buffer.size, remainingInChunk)
                    val read = input.read(buffer, 0, toRead)
                    if (read <= 0) break
                    partOut.write(buffer, 0, read)
                    wroteAny = true
                    remainingInChunk -= read
                    if (remainingInChunk == 0) {
                        partOut.close()
                        parts += partFile
                        partIndex++
                        remainingInChunk = chunkSizeBytes
                        partFile = File(outDir, "part_%03d.bin".format(partIndex))
                        partOut = FileOutputStream(partFile)
                        wroteAny = false
                    }
                }
            } finally {
                partOut.close()
            }
            if (wroteAny) {
                parts += partFile
            } else {
                partFile.delete()
            }
        }
        return parts
    }

    private fun mergeChunks(parts: List<File>, dest: File) {
        val buffer = ByteArray(16 * 1024)
        FileOutputStream(dest).use { out ->
            parts.forEach { part ->
                FileInputStream(part).use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                    }
                }
            }
        }
    }

    @Test
    fun chunkSplitAndMerge_preservesBytesAndSha256() {
        val originalFile = File(tempDir, "sample_video.bin")
        val payload = ByteArray(260 * 1024 + 317) // > 2 chunks of 100 KB
        Random(42L).nextBytes(payload)
        originalFile.writeBytes(payload)

        val chunks = splitFileIntoChunks(originalFile, 100 * 1024, File(tempDir, "parts"))
        assertEquals(3, chunks.size)
        assertEquals(100 * 1024L, chunks[0].length())
        assertEquals(100 * 1024L, chunks[1].length())
        assertEquals(60 * 1024L + 317L, chunks[2].length())

        val mergedFile = File(tempDir, "merged_video.bin")
        mergeChunks(chunks, mergedFile)

        assertArrayEquals(payload, mergedFile.readBytes())
        assertEquals(
            VaultCryptoManager.sha256Hex(originalFile),
            VaultCryptoManager.sha256Hex(mergedFile)
        )
    }

    @Test
    fun streamingEncryptAndDecrypt_usesUniqueNoncesPerChunk() {
        val key = generateAesKey()
        val wrongKey = generateAesKey()

        val sourceData = ByteArray(192 * 1024 + 55)
        Random(1234L).nextBytes(sourceData)
        val sourceFile = File(tempDir, "secret.bin").apply { writeBytes(sourceData) }

        val plainParts = splitFileIntoChunks(sourceFile, 64 * 1024, File(tempDir, "plain_parts"))
        assertTrue(plainParts.size >= 3)

        val ivs = mutableSetOf<String>()
        val encryptedParts = mutableListOf<Pair<File, String>>()

        plainParts.forEachIndexed { idx, part ->
            val encFile = File(tempDir, "enc_parts/chunk_$idx.enc")
            val result = VaultCryptoManager.encryptFileToChunk(part, encFile, key)
            assertTrue(result.encryptedBytesWritten > part.length())
            assertEquals(VaultCryptoManager.GCM_IV_LENGTH, result.ivBytes.size)
            assertTrue("IV must be unique per chunk", ivs.add(result.ivBase64))
            encryptedParts += encFile to result.ivBase64
        }

        // Reassemble decrypted stream across all chunks
        val out = ByteArrayOutputStream()
        encryptedParts.forEach { (encFile, ivB64) ->
            VaultCryptoManager.decryptChunkToStream(encFile, ivB64, key, out)
        }
        assertArrayEquals(sourceData, out.toByteArray())

        // Tampered ciphertext / wrong key must not match plaintext
        val (firstEnc, firstIv) = encryptedParts.first()
        val badOut = ByteArrayOutputStream()
        val failedWithWrongKey = try {
            VaultCryptoManager.decryptChunkToStream(firstEnc, firstIv, wrongKey, badOut)
            false
        } catch (_: Exception) {
            true
        }
        assertTrue("Decryption with wrong key should fail or produce empty invalid output", failedWithWrongKey || badOut.size() == 0)
    }

    @Test
    fun indexBackup_encryptedEnvelopeRoundTrip_preservesV3Fields() {
        val key = generateAesKey()
        val folders = listOf(
            FolderEntity(id = "f1", name = "Camera", colorKey = "blue", isStarred = true)
        )
        val files = listOf(
            FileEntity(
                id = "file1",
                name = "IMG_001.jpg",
                mimeType = "image/jpeg",
                sizeBytes = 4_200_000L,
                folderId = "f1",
                telegramFileId = "tg_full_1",
                telegramMessageId = 101L,
                storageMode = "TELEGRAM_CLOUD",
                sha256 = "abc123def456",
                thumbnailTelegramFileId = "tg_thumb_1",
                thumbnailLocalPath = "/tmp/thumb_1.jpg",
                isVerified = true
            )
        )
        val chunks = listOf(
            ChunkEntity(
                id = "c1",
                fileId = "file1",
                chunkIndex = 0,
                sizeBytes = 4_200_000L,
                telegramFileId = "tg_full_1",
                telegramMessageId = 101L,
                sha256 = "abc123def456",
                isEncrypted = true,
                ivBase64 = "c29tZWl2MTIzNDU2",
                uploadStatus = "COMPLETED",
                retryCount = 2,
                lastError = "HTTP 429 retry"
            )
        )

        val plainJson = IndexBackupManager.exportToJson(folders, files, chunks, "-100999888")
        val envelopeJson = IndexBackupManager.encryptIndexJson(plainJson, key)
        assertTrue(IndexBackupManager.isEncryptedEnvelope(envelopeJson))
        assertFalse(envelopeJson.contains("IMG_001.jpg"))

        val decryptedJson = IndexBackupManager.unwrapOrDecryptIndexJson(envelopeJson, key)
        val (parsedFolders, parsedFiles, parsedChunks) = IndexBackupManager.parseFromJson(decryptedJson)

        assertEquals(1, parsedFolders.size)
        assertEquals("Camera", parsedFolders[0].name)

        assertEquals(1, parsedFiles.size)
        assertEquals("tg_thumb_1", parsedFiles[0].thumbnailTelegramFileId)
        assertTrue(parsedFiles[0].isVerified)
        assertEquals("abc123def456", parsedFiles[0].sha256)

        assertEquals(1, parsedChunks.size)
        assertEquals("COMPLETED", parsedChunks[0].uploadStatus)
        assertEquals(2, parsedChunks[0].retryCount)
        assertEquals("HTTP 429 retry", parsedChunks[0].lastError)
    }

    @Test
    fun chunkLimit_enforces19MbOnStandardApiAndAllowsLargerOnCustomEndpoint() {
        val mb19 = 19L * 1024L * 1024L
        val mb45 = 45L * 1024L * 1024L

        assertEquals(mb19, TelegramBotClient.maxChunkBytes(null))
        assertEquals(mb19, TelegramBotClient.maxChunkBytes(""))
        assertEquals(mb19, TelegramBotClient.maxChunkBytes("https://api.telegram.org"))
        assertEquals(mb19, TelegramBotClient.clampChunkBytes(mb45, null))

        val customUrl = "https://tg-bot-api.myserver.local"
        assertTrue(TelegramBotClient.isCustomEndpoint(customUrl))
        assertTrue(TelegramBotClient.maxChunkBytes(customUrl) > mb19)
        assertEquals(mb45, TelegramBotClient.clampChunkBytes(mb45, customUrl))
        assertNotEquals(mb19, TelegramBotClient.maxChunkBytes(customUrl))
    }

    @Test
    fun mockWebServer_sendDocumentWithRetry_honors429RetryAfter() = runBlocking {
        val delays = mutableListOf<Long>()
        val client = TelegramBotClient(
            defaultBaseUrl = server.url("/").toString().trimEnd('/'),
            client = OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build(),
            delayFn = { ms -> delays += ms }
        )

        server.enqueue(
            MockResponse()
                .setResponseCode(429)
                .setBody("""{"ok":false,"error_code":429,"description":"Too Many Requests: retry after 2","parameters":{"retry_after":2}}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"ok":true,"result":{"message_id":77,"document":{"file_id":"BQAC_OK_77"}}}""")
        )

        val chunkFile = File(tempDir, "part_000.bin").apply { writeText("hello telegram") }
        val failedCallbacks = mutableListOf<Triple<Int, String, Long>>()

        val res = client.sendDocumentWithRetry(
            botToken = "123:ABC",
            chatId = "-1001234",
            file = chunkFile,
            uploadFileName = "part_000.bin",
            onAttemptFailed = { attempt, error, waitSec ->
                failedCallbacks += Triple(attempt, error, waitSec)
            }
        )

        assertTrue(res.ok)
        assertEquals("BQAC_OK_77", res.fileId)
        assertEquals(77L, res.messageId)
        assertEquals(2, server.requestCount)
        assertEquals(listOf(2000L), delays)
        assertEquals(1, failedCallbacks.size)
        assertEquals(2L, failedCallbacks[0].third)
    }

    @Test
    fun mockWebServer_pinChatMessage_and_fetchPinnedIndexDocument() = runBlocking {
        val baseUrl = server.url("/").toString().trimEnd('/')
        val client = TelegramBotClient(
            defaultBaseUrl = baseUrl,
            client = OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build()
        )

        // 1. pinChatMessage
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true,"result":true}"""))
        val pinned = client.pinChatMessage("123:ABC", "-100555", 99L)
        assertTrue(pinned)
        val pinReq = server.takeRequest()
        assertTrue(pinReq.path!!.contains("/bot123:ABC/pinChatMessage"))
        val pinBody = pinReq.body.readUtf8()
        assertTrue(pinBody.contains("chat_id=-100555"))
        assertTrue(pinBody.contains("message_id=99"))

        // 2. fetchPinnedIndexDocument (getChat -> getFile -> download file)
        val expectedIndexJson = """{"schema":"telefy_encrypted_index_v1","iv":"abc","payload":"xyz"}"""
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"ok":true,"result":{"id":-100555,"pinned_message":{"message_id":99,"document":{"file_id":"IDX_99","file_name":"telefy_index.json"}}}}"""
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"ok":true,"result":{"file_id":"IDX_99","file_path":"documents/telefy_index.json"}}"""
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(expectedIndexJson)
        )

        val fetched = client.fetchPinnedIndexDocument(
            botToken = "123:ABC",
            chatId = "-100555",
            tempDir = tempDir
        )
        assertTrue(fetched.ok)
        assertEquals("IDX_99", fetched.fileId)
        assertEquals(99L, fetched.messageId)
        assertEquals(expectedIndexJson, fetched.contentText)
    }

    @Test
    fun zipArchive_compressAndExtractRoundTrip_deduplicatesNames() {
        val fileA = File(tempDir, "notes.txt").apply { writeText("Hello Telefy A") }
        val fileB = File(tempDir, "notes_copy.txt").apply { writeText("Hello Telefy B") }

        val zipBytesOut = ByteArrayOutputStream()
        val count = ZipArchiveManager.compressFilesToZip(
            entries = listOf("notes.txt" to fileA, "notes.txt" to fileB),
            outputStream = zipBytesOut
        )
        assertEquals(2, count)

        val extractDir = File(tempDir, "extracted")
        val res = ZipArchiveManager.extractZipToDirectory(
            inputStream = ByteArrayInputStream(zipBytesOut.toByteArray()),
            destDir = extractDir
        )
        assertEquals(2, res.extractedFiles.size)
        val contents = res.extractedFiles.map { it.readText() }.toSet()
        assertEquals(setOf("Hello Telefy A", "Hello Telefy B"), contents)
        assertEquals(setOf("notes.txt", "notes_2.txt"), res.extractedFiles.map { it.name }.toSet())
    }

    @Test(expected = SecurityException::class)
    fun zipArchive_blocksZipSlipTraversalPath() {
        val maliciousZip = ByteArrayOutputStream()
        ZipOutputStream(maliciousZip).use { zos ->
            zos.putNextEntry(ZipEntry("../../evil.sh"))
            zos.write("echo pwned".toByteArray())
            zos.closeEntry()
        }
        val extractDir = File(tempDir, "safe_out")
        ZipArchiveManager.extractZipToDirectory(
            inputStream = ByteArrayInputStream(maliciousZip.toByteArray()),
            destDir = extractDir
        )
    }

    @Test
    fun uploadActionReceiver_exposesStableCancelAction() {
        assertEquals("com.example.ACTION_CANCEL_UPLOAD", UploadActionReceiver.ACTION_CANCEL_UPLOAD)
    }

    @Test
    fun formatters_handlesExtensionsTrashCountdownAndApkCategory() {
        assertEquals("photo.jpg", Formatters.formatDisplayFileName("photo.jpg", showExtensions = true))
        assertEquals("photo", Formatters.formatDisplayFileName("photo.jpg", showExtensions = false))
        assertEquals(".nomedia", Formatters.formatDisplayFileName(".nomedia", showExtensions = false))

        assertEquals(FileCategory.APP, Formatters.classifyMime("application/vnd.android.package-archive", "app.apk"))
        assertEquals(FileCategory.APP, Formatters.classifyMime("application/octet-stream", "Telefy.APK"))

        val now = System.currentTimeMillis()
        val fiveDaysAgo = now - (5L * 24L * 60L * 60L * 1000L)
        assertEquals(25, Formatters.trashDaysRemaining(fiveDaysAgo, retentionDays = 30))
        assertEquals(30, Formatters.trashDaysRemaining(now, retentionDays = 30))
        assertEquals(0, Formatters.trashDaysRemaining(now - (45L * 24L * 60L * 60L * 1000L), retentionDays = 30))
    }

    @Test
    fun deviceStorageBrowser_sortsAndFiltersHiddenItems() {
        val sample = listOf(
            DeviceFileItem(File("/a.txt"), "zebra.txt", "/zebra.txt", false, 500L, 100L, "text/plain", FileCategory.TEXT),
            DeviceFileItem(File("/m"), "Music", "/Music", true, 0L, 300L, "resource/folder", FileCategory.OTHER),
            DeviceFileItem(File("/d"), "Documents", "/Documents", true, 0L, 200L, "resource/folder", FileCategory.OTHER),
            DeviceFileItem(File("/b.jpg"), "alpha.jpg", "/alpha.jpg", false, 2000L, 400L, "image/jpeg", FileCategory.IMAGE)
        )

        val foldersFirstNameAsc = DeviceStorageBrowser.sortDeviceItems(sample, "NAME", sortAsc = true, showFoldersFirst = true)
        assertEquals(listOf("Documents", "Music", "alpha.jpg", "zebra.txt"), foldersFirstNameAsc.map { it.name })

        val mixedNameAsc = DeviceStorageBrowser.sortDeviceItems(sample, "NAME", sortAsc = true, showFoldersFirst = false)
        assertEquals(listOf("alpha.jpg", "Documents", "Music", "zebra.txt"), mixedNameAsc.map { it.name })

        val bySizeDesc = DeviceStorageBrowser.sortDeviceItems(sample, "SIZE", sortAsc = false, showFoldersFirst = false)
        assertEquals("alpha.jpg", bySizeDesc.first().name)

        // Verify listDirectory respects showHidden
        val testFolder = File(tempDir, "storage_root").apply { mkdirs() }
        File(testFolder, ".secret").writeText("hidden")
        File(testFolder, "Pictures").mkdirs()
        File(testFolder, "note.txt").writeText("hello")

        val withoutHidden = runBlocking {
            DeviceStorageBrowser.listDirectory(testFolder, showHidden = false, sortBy = "NAME", sortAsc = true, showFoldersFirst = true)
        }
        assertEquals(listOf("Pictures", "note.txt"), withoutHidden.map { it.name })

        val withHidden = runBlocking {
            DeviceStorageBrowser.listDirectory(testFolder, showHidden = true, sortBy = "NAME", sortAsc = true, showFoldersFirst = true)
        }
        assertEquals(listOf("Pictures", ".secret", "note.txt"), withHidden.map { it.name })
    }

    @Test
    fun userSettings_dualModeRouting_handlesBotAccountAndBoth() {
        val none = UserSettings()
        assertFalse(none.isBotApiConfigured)
        assertFalse(none.isAccountConfigured)
        assertFalse(none.isTelegramConfigured)
        assertFalse(none.usesBotApiUpload)
        assertFalse(none.usesSavedMessagesUpload)
        assertEquals("Not connected", none.activeCloudSummary)

        val botOnly = UserSettings(
            telegramBotToken = "123:ABC",
            telegramChatId = "-100123456",
            cloudBackendMode = UserSettings.MODE_ACCOUNT_SAVED
        )
        assertTrue(botOnly.isBotApiConfigured)
        assertFalse(botOnly.isAccountConfigured)
        assertTrue(botOnly.isTelegramConfigured)
        assertTrue(botOnly.usesBotApiUpload)
        assertFalse(botOnly.usesSavedMessagesUpload)
        assertEquals("Bot API + Channel", botOnly.activeCloudSummary)

        val accountOnly = UserSettings(
            telegramAccountConnected = true,
            telegramAccountUserId = 987654321L,
            cloudBackendMode = UserSettings.MODE_BOT_API
        )
        assertFalse(accountOnly.isBotApiConfigured)
        assertTrue(accountOnly.isAccountConfigured)
        assertTrue(accountOnly.isTelegramConfigured)
        assertFalse(accountOnly.usesBotApiUpload)
        assertTrue(accountOnly.usesSavedMessagesUpload)
        assertEquals("Saved Messages", accountOnly.activeCloudSummary)

        val bothPickBot = UserSettings(
            telegramBotToken = "123:ABC",
            telegramChatId = "-100123456",
            telegramAccountConnected = true,
            telegramAccountUserId = 987654321L,
            cloudBackendMode = UserSettings.MODE_BOT_API
        )
        assertTrue(bothPickBot.usesBotApiUpload)
        assertFalse(bothPickBot.usesSavedMessagesUpload)
        assertEquals("Bot API + Channel", bothPickBot.activeCloudSummary)

        val bothPickAccount = bothPickBot.copy(cloudBackendMode = UserSettings.MODE_ACCOUNT_SAVED)
        assertFalse(bothPickAccount.usesBotApiUpload)
        assertTrue(bothPickAccount.usesSavedMessagesUpload)
        assertEquals("Saved Messages", bothPickAccount.activeCloudSummary)

        val bothActive = bothPickBot.copy(cloudBackendMode = UserSettings.MODE_BOTH)
        assertTrue(bothActive.usesBotApiUpload)
        assertTrue(bothActive.usesSavedMessagesUpload)
        assertEquals("Bot API + Saved Messages", bothActive.activeCloudSummary)
    }

    @Test
    fun inferPlaybackMimeType_resolvesVideoAndAudioForOctetStream() {
        assertEquals("video/mp4", inferPlaybackMimeType("clip.mp4", "application/octet-stream", isVideo = true))
        assertEquals("video/x-matroska", inferPlaybackMimeType("movie.mkv", "", isVideo = true))
        assertEquals("audio/mpeg", inferPlaybackMimeType("song.mp3", "application/octet-stream", isVideo = false))
        assertEquals("audio/flac", inferPlaybackMimeType("track.flac", "*/*", isVideo = false))
        assertEquals("audio/mp4", inferPlaybackMimeType("voice.m4a", "audio/mp4", isVideo = false))
        assertEquals("video/mp4", inferPlaybackMimeType("part_000.bin", "application/octet-stream", isVideo = true))
        assertEquals("audio/mpeg", inferPlaybackMimeType("part_000.bin", "application/octet-stream", isVideo = false))
    }

    @Test
    fun computeDockSlotIndex_clampsAndMapsHorizontally() {
        assertEquals(0, computeDockSlotIndex(-20f, 500f, 5))
        assertEquals(0, computeDockSlotIndex(10f, 500f, 5))
        assertEquals(2, computeDockSlotIndex(250f, 500f, 5))
        assertEquals(4, computeDockSlotIndex(499f, 500f, 5))
        assertEquals(4, computeDockSlotIndex(700f, 500f, 5))
        assertEquals(0, computeDockSlotIndex(100f, 0f, 5))
    }

    @Test
    fun faceClustering_groupsSimilarFacesAndSeparatesDistinctOnes() {
        val avatarA = File(tempDir, "a.jpg").apply { writeText("a") }
        val avatarB = File(tempDir, "b.jpg").apply { writeText("b") }
        val ref1 = PersonMediaRef("p1", "one.jpg", Uri.EMPTY, 1)
        val ref2 = PersonMediaRef("p2", "two.jpg", Uri.EMPTY, 1)
        val ref3 = PersonMediaRef("p3", "three.jpg", Uri.EMPTY, 1)

        val obs = listOf(
            FaceObservation("o1", ref1, floatArrayOf(0.95f, 0.25f, 0.1f, 0f), avatarA),
            FaceObservation("o2", ref2, floatArrayOf(0.93f, 0.28f, 0.08f, 0f), avatarA),
            FaceObservation("o3", ref3, floatArrayOf(0.05f, 0.1f, 0.96f, 0.2f), avatarB)
        )

        val simSame = PeopleFaceScanner.cosineSimilarity(obs[0].featureVector, obs[1].featureVector)
        val simDiff = PeopleFaceScanner.cosineSimilarity(obs[0].featureVector, obs[2].featureVector)
        assertTrue(simSame > 0.95f)
        assertTrue(simDiff < 0.30f)

        val clusters = PeopleFaceScanner.clusterObservations(obs, similarityThreshold = 0.78f)
        assertEquals(2, clusters.size)
        assertEquals(2, clusters[0].items.size)
        assertEquals(1, clusters[1].items.size)
        assertEquals("Person 1", clusters[0].defaultLabel)
        assertEquals("Person 2", clusters[1].defaultLabel)
    }

    @Test
    fun countryDialCodes_formatsE164AndValidatesLocalPhone() {
        assertEquals("+8801712345678", formatE164Phone("+880", "01712 345678"))
        assertEquals("+8801712345678", formatE164Phone("+880", "+8801712345678"))
        assertEquals("+919876543210", formatE164Phone("+91", "98765-43210"))
        assertEquals("+12025550148", formatE164Phone("+1", "202 555 0148"))

        assertFalse(isValidLocalPhone(""))
        assertFalse(isValidLocalPhone("01712"))
        assertTrue(isValidLocalPhone("01712 345678"))
        assertTrue(isValidLocalPhone("+8801712345678"))
    }

    @Test
    fun telegramBuildCredentials_ignoresPlaceholdersAndPrefersBuildConfig() {
        assertEquals(0, TelegramBuildCredentials.resolveApiId("YOUR_TELEGRAM_API_ID", ""))
        assertEquals("", TelegramBuildCredentials.resolveApiHash("YOUR_TELEGRAM_API_HASH", ""))
        assertEquals(1234567, TelegramBuildCredentials.resolveApiId("1234567", "9999999"))
        assertEquals("abcdef0123456789", TelegramBuildCredentials.resolveApiHash("abcdef0123456789", "fallbackhash1234"))
        assertEquals(9999999, TelegramBuildCredentials.resolveApiId("YOUR_TELEGRAM_API_ID", "9999999"))
        assertEquals("fallbackhash1234", TelegramBuildCredentials.resolveApiHash("MY_HASH", "fallbackhash1234"))
        assertEquals(0, TelegramBuildCredentials.resolveApiId("not_a_number", ""))
    }

    @Test
    fun mockWebServer_sendVideoWithFallback_streamsAndFallsBackToDocument() = runBlocking {
        val baseUrl = server.url("/").toString().trimEnd('/')
        val client = TelegramBotClient(
            defaultBaseUrl = baseUrl,
            client = OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build(),
            delayFn = { }
        )

        val videoFile = File(tempDir, "clip.mp4").apply { writeBytes(ByteArray(1024) { 7 }) }
        val progressSeen = mutableListOf<Pair<Long, Long>>()

        // 1. Direct sendVideo succeeds with supports_streaming=true
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"ok":true,"result":{"message_id":401,"video":{"file_id":"BAAC_VID_401"}}}""")
        )
        val okRes = client.sendVideoWithFallback(
            botToken = "123:ABC",
            chatId = "-100555",
            file = videoFile,
            uploadFileName = "clip.mp4",
            width = 1280,
            height = 720,
            durationSeconds = 12,
            onProgress = { w, t -> progressSeen += w to t }
        )
        assertTrue(okRes.ok)
        assertEquals("BAAC_VID_401", okRes.fileId)
        assertEquals(401L, okRes.messageId)
        assertTrue(progressSeen.isNotEmpty())
        assertEquals(1024L, progressSeen.last().first)
        val req1 = server.takeRequest()
        assertTrue(req1.path!!.contains("/sendVideo"))
        assertTrue(req1.body.readUtf8().contains("supports_streaming"))

        // 2. When sendVideo rejects, falls back cleanly to sendDocument
        server.enqueue(
            MockResponse().setResponseCode(400)
                .setBody("""{"ok":false,"description":"Bad Request: wrong file format"}""")
        )
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"ok":true,"result":{"message_id":402,"document":{"file_id":"BQAC_DOC_402"}}}""")
        )
        val fallbackRes = client.sendVideoWithFallback(
            botToken = "123:ABC",
            chatId = "-100555",
            file = videoFile,
            uploadFileName = "clip.mkv",
            mimeType = "video/x-matroska"
        )
        assertTrue(fallbackRes.ok)
        assertEquals("BQAC_DOC_402", fallbackRes.fileId)
        assertTrue(server.takeRequest().path!!.contains("/sendVideo"))
        assertTrue(server.takeRequest().path!!.contains("/sendDocument"))
    }

    @Test
    fun mediaPlayerHelpers_formatRepeatShuffleAndPrevBehavior() {
        assertEquals("0:05", formatPlayerMs(5_000L))
        assertEquals("2:15", formatPlayerMs(135_000L))
        assertEquals("1:01:05", formatPlayerMs(3_665_000L))

        assertEquals("1x", formatSpeedLabel(1.0f))
        assertEquals("1.25x", formatSpeedLabel(1.25f))
        assertEquals("2x", formatSpeedLabel(2.0f))

        assertEquals(AudioRepeatMode.ALL, AudioRepeatMode.OFF.next())
        assertEquals(AudioRepeatMode.ONE, AudioRepeatMode.ALL.next())
        assertEquals(AudioRepeatMode.OFF, AudioRepeatMode.ONE.next())

        // Auto-advance at end: OFF stops (null), ALL wraps (0), ONE repeats current
        assertEquals(null, computeNextTrackIndex(2, 3, false, AudioRepeatMode.OFF, isAutoAdvance = true))
        assertEquals(0, computeNextTrackIndex(2, 3, false, AudioRepeatMode.ALL, isAutoAdvance = true))
        assertEquals(2, computeNextTrackIndex(2, 3, false, AudioRepeatMode.ONE, isAutoAdvance = true))
        // Manual next wraps smoothly
        assertEquals(0, computeNextTrackIndex(2, 3, false, AudioRepeatMode.OFF, isAutoAdvance = false))
        // Shuffle always picks a different index when size > 1
        val shuffled = computeNextTrackIndex(1, 3, true, AudioRepeatMode.OFF, isAutoAdvance = false, kotlin.random.Random(42))
        assertNotEquals(1, shuffled)

        // Prev restarts track if > 3s played, otherwise moves to previous (wrapping to last)
        assertEquals(1 to true, computePrevTrackIndex(1, 3, 5_000L))
        assertEquals(0 to false, computePrevTrackIndex(1, 3, 1_500L))
        assertEquals(2 to false, computePrevTrackIndex(0, 3, 500L))
    }

    @Test
    fun mockWebServer_pinChatMessageDetailed_surfacesExactTelegramError() = runBlocking {
        val baseUrl = server.url("/").toString().trimEnd('/')
        val client = TelegramBotClient(defaultBaseUrl = baseUrl, delayFn = {})

        server.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setBody("""{"ok":false,"error_code":400,"description":"Bad Request: not enough rights to manage pinned messages in the chat"}""")
        )
        val failRes = client.pinChatMessageDetailed("123:ABC", "-100999", 42L, baseUrl = baseUrl)
        assertFalse(failRes.ok)
        assertEquals(400, failRes.errorCode)
        assertTrue(failRes.error!!.contains("not enough rights", ignoreCase = true))

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true,"result":true}"""))
        val okRes = client.pinChatMessageDetailed("123:ABC", "-100999", 42L, baseUrl = baseUrl)
        assertTrue(okRes.ok)
    }

    @Test
    fun mockWebServer_fetchPinnedIndexDocument_handlesMissingResultGracefully() = runBlocking {
        val baseUrl = server.url("/").toString().trimEnd('/')
        val client = TelegramBotClient(defaultBaseUrl = baseUrl, delayFn = {})

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))
        val missingResult = client.fetchPinnedIndexDocument("123:ABC", "-100999", tempDir, baseUrl = baseUrl)
        assertFalse(missingResult.ok)
        assertTrue(!missingResult.error.isNullOrBlank())

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true,"result":{"id":-100999}}"""))
        val noPinned = client.fetchPinnedIndexDocument("123:ABC", "-100999", tempDir, baseUrl = baseUrl)
        assertFalse(noPinned.ok)
        assertTrue(noPinned.error!!.contains("No pinned index", ignoreCase = true))
    }

    @Test
    fun indexBackupManager_exportsCompactJsonAndSkipsMalformedEntries() {
        val folder = FolderEntity(id = "f1", name = "Trips", parentId = null, colorKey = "cyan", isStarred = false, isTrashed = false, trashedAt = null, isVault = false, createdAt = 10L, updatedAt = 10L)
        val compactJson = IndexBackupManager.exportToJson(listOf(folder), emptyList(), emptyList(), "-1001")
        assertFalse(compactJson.contains("\n  "))

        val dirtyJson = """
            {
              "schema": "telefy_cloud_backup_v3",
              "folders": [{"id": "f1", "name": "Trips"}, {"bad": true}, "oops"],
              "files": [{"id": "missing_name"}],
              "chunks": [{"id": "c1", "fileId": ""}]
            }
        """.trimIndent()
        val (folders, files, chunks) = IndexBackupManager.parseFromJson(dirtyJson)
        assertEquals(1, folders.size)
        assertEquals("Trips", folders.first().name)
        assertEquals(0, files.size)
        assertEquals(0, chunks.size)
    }
}
