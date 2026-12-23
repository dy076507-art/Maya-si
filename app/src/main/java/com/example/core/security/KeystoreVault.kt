package com.example.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts the user-provided Gemini API key at rest using an Android Keystore AES-256-GCM key.
 * Stored exclusively in app-private noBackupFilesDir so keys never enter cloud backups or logs.
 */
class KeystoreVault(private val context: Context) {

    private val vaultFile: File
        get() = File(context.noBackupFilesDir, VAULT_FILE_NAME)

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    suspend fun saveApiKey(rawKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = rawKey.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("API key cannot be empty."))
        }
        runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
            val combined = "${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(ciphertext, Base64.NO_WRAP)}"
            vaultFile.parentFile?.mkdirs()
            vaultFile.writeText(combined, Charsets.UTF_8)
        }
    }

    suspend fun readApiKey(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val file = vaultFile
            if (!file.exists()) return@runCatching null
            val parts = file.readText(Charsets.UTF_8).split(":")
            if (parts.size != 2) return@runCatching null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8).takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    suspend fun clearApiKey(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (vaultFile.exists()) vaultFile.delete() else true
        }.getOrDefault(false)
    }

    fun hasStoredKey(): Boolean = vaultFile.exists() && vaultFile.length() > 0L

    fun getMaskedHint(key: String): String {
        val trimmed = key.trim()
        if (trimmed.length <= 8) return "••••••••"
        return "${trimmed.take(4)}••••••••${trimmed.takeLast(4)}"
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "maya_gemini_api_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val VAULT_FILE_NAME = "maya_gemini_vault.enc"

        fun validateKeyFormat(raw: String): String? {
            val key = raw.trim()
            return when {
                key.isEmpty() -> "Enter or paste your Gemini API key."
                key.contains(' ') || key.contains('\n') -> "API key must not contain spaces or line breaks."
                key.length < 20 -> "API key looks too short to be valid."
                !key.matches(Regex("^[A-Za-z0-9_\\-]{20,256}$")) -> "API key contains unexpected characters."
                else -> null
            }
        }
    }
}
