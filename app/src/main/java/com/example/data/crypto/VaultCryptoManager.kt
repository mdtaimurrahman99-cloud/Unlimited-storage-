package com.example.data.crypto

import android.util.Base64
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedBytesResult(
    val cipherBytes: ByteArray,
    val ivBase64: String
)

data class StreamingEncryptResult(
    val ivBase64: String,
    val ivBytes: ByteArray,
    val encryptedBytesWritten: Long
)

/**
 * Streaming, chunk-based AES-256-GCM cryptography manager.
 * Each chunk receives a fresh cryptographically random 12-byte IV/nonce.
 * Uses bounded 64 KB buffers via CipherOutputStream / CipherInputStream so large
 * videos never load fully into memory (prevents OOM).
 */
object VaultCryptoManager {
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    const val GCM_IV_LENGTH = 12
    const val GCM_TAG_LENGTH_BITS = 128
    private const val STREAM_BUFFER_BYTES = 64 * 1024

    private val secureRandom = SecureRandom()

    fun generateRandomIv(): ByteArray = ByteArray(GCM_IV_LENGTH).also { secureRandom.nextBytes(it) }

    fun generateSaltBase64(): String {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun deriveAesKey(passphrase: String, saltBase64: String): SecretKey {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGO)
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }

    fun hashPassphraseForVerification(passphrase: String, saltBase64: String): String {
        val key = deriveAesKey(passphrase, saltBase64)
        val verifierDigest = MessageDigest.getInstance("SHA-256").digest(key.encoded)
        return Base64.encodeToString(verifierDigest, Base64.NO_WRAP)
    }

    fun verifyPassphrase(passphrase: String, saltBase64: String, expectedHash: String): SecretKey? {
        val key = deriveAesKey(passphrase, saltBase64)
        val actualDigest = MessageDigest.getInstance("SHA-256").digest(key.encoded)
        val actualHash = Base64.encodeToString(actualDigest, Base64.NO_WRAP)
        return if (MessageDigest.isEqual(actualHash.toByteArray(), expectedHash.toByteArray())) {
            key
        } else {
            null
        }
    }

    /**
     * Streams plaintext from [input] into [output] encrypted with AES-256-GCM
     * using a fresh random 12-byte IV/nonce. Safe for huge videos without OOM.
     */
    fun encryptStream(
        input: InputStream,
        output: OutputStream,
        key: SecretKey,
        ivBytes: ByteArray = generateRandomIv()
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, ivBytes))
        val buf = ByteArray(STREAM_BUFFER_BYTES)
        CipherOutputStream(output, cipher).use { cipherOut ->
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                cipherOut.write(buf, 0, read)
            }
            cipherOut.flush()
        }
        return ivBytes
    }

    /**
     * Streams AES-256-GCM ciphertext from [input] into [output] using [ivBytes].
     * Never allocates the whole file in memory.
     */
    fun decryptStream(
        input: InputStream,
        output: OutputStream,
        ivBytes: ByteArray,
        key: SecretKey
    ): Long {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, ivBytes))
        val buf = ByteArray(STREAM_BUFFER_BYTES)
        var totalWritten = 0L
        CipherInputStream(input, cipher).use { cipherIn ->
            while (true) {
                val read = cipherIn.read(buf)
                if (read <= 0) break
                output.write(buf, 0, read)
                totalWritten += read
            }
        }
        return totalWritten
    }

    /**
     * Encrypts a chunk file directly to [destFile] using streaming I/O and a fresh unique nonce.
     */
    fun encryptFileToChunk(
        sourceFile: File,
        destFile: File,
        key: SecretKey
    ): StreamingEncryptResult {
        destFile.parentFile?.mkdirs()
        val iv = generateRandomIv()
        FileInputStream(sourceFile).use { input ->
            FileOutputStream(destFile).use { output ->
                encryptStream(input, output, key, iv)
            }
        }
        return StreamingEncryptResult(
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            ivBytes = iv,
            encryptedBytesWritten = destFile.length()
        )
    }

    /**
     * Decrypts an encrypted chunk file into [output] using streaming I/O (bounded 64 KB buffer).
     */
    fun decryptChunkToStream(
        encryptedFile: File,
        ivBase64: String,
        key: SecretKey,
        output: OutputStream
    ): Long {
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
        FileInputStream(encryptedFile).use { input ->
            return decryptStream(input, output, iv, key)
        }
    }

    fun encryptBytes(plainBytes: ByteArray, key: SecretKey): EncryptedBytesResult {
        val iv = generateRandomIv()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        val encrypted = cipher.doFinal(plainBytes)
        return EncryptedBytesResult(
            cipherBytes = encrypted,
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        )
    }

    fun decryptBytes(cipherBytes: ByteArray, ivBase64: String, key: SecretKey): ByteArray {
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return cipher.doFinal(cipherBytes)
    }

    fun encryptString(text: String, key: SecretKey): Pair<String, String> {
        val res = encryptBytes(text.toByteArray(Charsets.UTF_8), key)
        return Base64.encodeToString(res.cipherBytes, Base64.NO_WRAP) to res.ivBase64
    }

    fun decryptString(cipherBase64: String, ivBase64: String, key: SecretKey): String {
        val cipherBytes = Base64.decode(cipherBase64, Base64.NO_WRAP)
        return String(decryptBytes(cipherBytes, ivBase64, key), Charsets.UTF_8)
    }

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(STREAM_BUFFER_BYTES)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
