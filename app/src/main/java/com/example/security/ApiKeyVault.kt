package com.example.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.ai.AiProviderType
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface KeyVault {
    fun saveApiKey(provider: AiProviderType, apiKey: String)
    fun getApiKey(provider: AiProviderType): String?
    fun deleteApiKey(provider: AiProviderType)
    fun clearAllKeys()
    fun hasApiKey(provider: AiProviderType): Boolean
    fun getMaskedKey(provider: AiProviderType): String?
}

/**
 * Encrypts BYOK API keys locally using an Android Keystore AES-256-GCM key.
 * Keys are never logged, never stored in Room, and never included in backups.
 */
class AndroidKeystoreVault(context: Context) : KeyVault {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun saveApiKey(provider: AiProviderType, apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            deleteApiKey(provider)
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(iv + ciphertext, Base64.NO_WRAP)
        prefs.edit().putString(keyFor(provider), encoded).apply()
    }

    override fun getApiKey(provider: AiProviderType): String? {
        val encoded = prefs.getString(keyFor(provider), null) ?: return null
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH) return null
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    override fun deleteApiKey(provider: AiProviderType) {
        prefs.edit().remove(keyFor(provider)).apply()
    }

    override fun clearAllKeys() {
        prefs.edit().clear().apply()
    }

    override fun hasApiKey(provider: AiProviderType): Boolean =
        !getApiKey(provider).isNullOrBlank()

    override fun getMaskedKey(provider: AiProviderType): String? {
        val raw = getApiKey(provider) ?: return null
        return maskApiKey(raw)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun keyFor(provider: AiProviderType): String = "enc_key_${provider.name}"

    companion object {
        private const val PREFS_NAME = "nexus_ultra_keystore_vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "nexus_ultra_api_vault_aes_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12

        fun maskApiKey(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.length <= 8) return "••••••••"
            return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
        }
    }
}

class InMemoryKeyVault : KeyVault {
    private val map = mutableMapOf<AiProviderType, String>()

    override fun saveApiKey(provider: AiProviderType, apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) map.remove(provider) else map[provider] = trimmed
    }

    override fun getApiKey(provider: AiProviderType): String? = map[provider]

    override fun deleteApiKey(provider: AiProviderType) {
        map.remove(provider)
    }

    override fun clearAllKeys() {
        map.clear()
    }

    override fun hasApiKey(provider: AiProviderType): Boolean = !map[provider].isNullOrBlank()

    override fun getMaskedKey(provider: AiProviderType): String? =
        map[provider]?.let { AndroidKeystoreVault.maskApiKey(it) }
}
