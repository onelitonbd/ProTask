package com.onelitonbd.protask.provider

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Keystore-backed AES/GCM storage. API keys are never written as plaintext preferences. */
class ProviderVault(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("provider_vault_v1", Context.MODE_PRIVATE)

    @Synchronized
    fun save(config: ProviderConfig) {
        require(config.label.length <= 80 && config.modelId.length <= 200 && config.baseUrl.length <= 500)
        require(config.apiKey.length <= 4096)
        val payload = JSONObject()
            .put("id", config.id)
            .put("label", config.label)
            .put("baseUrl", config.baseUrl)
            .put("apiKey", config.apiKey)
            .put("modelId", config.modelId)
            .put("protocol", config.protocol.name)
            .toString()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(payload.toByteArray(Charsets.UTF_8))
        val stored = Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
        check(preferences.edit().putString(KEY_CONFIG, stored).commit()) { "Provider settings could not be saved." }
    }

    @Synchronized
    fun load(): ProviderConfig? {
        val stored = preferences.getString(KEY_CONFIG, null) ?: return null
        return runCatching {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            require(bytes.size > IV_LENGTH)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, bytes.copyOfRange(0, IV_LENGTH)))
            val json = JSONObject(String(cipher.doFinal(bytes.copyOfRange(IV_LENGTH, bytes.size)), Charsets.UTF_8))
            ProviderConfig(
                id = json.getString("id"),
                label = json.getString("label"),
                baseUrl = json.getString("baseUrl"),
                apiKey = json.getString("apiKey"),
                modelId = json.getString("modelId"),
                protocol = ProviderProtocol.valueOf(json.optString("protocol", ProviderProtocol.OPENAI_CHAT_COMPLETIONS.name)),
            )
        }.getOrNull()
    }

    @Synchronized
    fun clear() {
        preferences.edit().remove(KEY_CONFIG).commit()
        runCatching {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (store.containsAlias(KEY_ALIAS)) store.deleteEntry(KEY_ALIAS)
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    companion object {
        private const val KEY_ALIAS = "protask.provider.credentials.v1"
        private const val KEY_CONFIG = "encrypted_provider_config"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
    }
}
