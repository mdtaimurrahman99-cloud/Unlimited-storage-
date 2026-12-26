package com.example.data.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts sensitive DataStore secrets (Bot Token, Channel ID, Custom Endpoint, Vault PIN verifier)
 * using a hardware-backed AES-256-GCM key stored in AndroidKeyStore.
 * Zero plaintext secrets are persisted on disk.
 */
object KeystoreSecretStore {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val ALIAS_PREFS_KEY = "telefy_prefs_master_v1"
    private const val ALIAS_FILES_KEY = "telefy_files_master_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val PREFIX = "ks1:"

    @Synchronized
    private fun getOrCreateKey(alias: String): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(alias, null)
        if (existing is SecretKey) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    /**
     * Returns the persistent AndroidKeyStore AES-256-GCM key used for optional
     * app-wide file encryption ("Encrypt all files") and daily encrypted index backups.
     */
    fun getFilesMasterKey(): SecretKey = getOrCreateKey(ALIAS_FILES_KEY)

    fun getFilesMasterKeyOrNull(): SecretKey? = try {
        getOrCreateKey(ALIAS_FILES_KEY)
    } catch (_: Exception) {
        null
    }

    fun isEncrypted(storedValue: String?): Boolean =
        !storedValue.isNullOrEmpty() && storedValue.startsWith(PREFIX)

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return try {
            val key = getOrCreateKey(ALIAS_PREFS_KEY)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
            "$PREFIX$ivB64:$dataB64"
        } catch (_: Exception) {
            // Never silently return raw secrets on Keystore failure; return empty so caller handles cleanly
            ""
        }
    }

    /**
     * Decrypts a Keystore-sealed string. If a legacy plaintext value is encountered
     * from an older app version, it is returned safely so Preferences can migrate it in place.
     */
    fun decrypt(storedValue: String?): String {
        if (storedValue.isNullOrEmpty()) return ""
        if (!storedValue.startsWith(PREFIX)) {
            // Legacy plaintext migration support
            return storedValue
        }
        return try {
            val body = storedValue.removePrefix(PREFIX)
            val sepIdx = body.indexOf(':')
            if (sepIdx <= 0) return ""
            val iv = Base64.decode(body.substring(0, sepIdx), Base64.NO_WRAP)
            val cipherBytes = Base64.decode(body.substring(sepIdx + 1), Base64.NO_WRAP)
            val key = getOrCreateKey(ALIAS_PREFS_KEY)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }
}
