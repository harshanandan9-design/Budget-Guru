package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
private const val KEY_ALIAS = "budget_guru_user_ai_key_v1"
private const val PREFS_NAME = "budget_guru_ai_credentials"
private const val ENCRYPTED_PREFIX = "enc_v1:"
private const val PLAIN_FALLBACK_PREFIX = "plain_v1:"
private const val TAG = "UserAiKeyStore"

enum class UserAiModelOption(
    val modelId: String,
    val displayName: String,
    val subtitle: String,
    val thinkingLevel: String
) {
    FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Flash-Lite",
        subtitle = "Recommended • Ultra-fast & generous free-tier quota",
        thinkingLevel = "MINIMAL"
    ),
    FLASH(
        modelId = "gemini-3.8-flash",
        displayName = "Gemini 3.8 Flash",
        subtitle = "Deeper reasoning for complex debt & wealth trade-offs",
        thinkingLevel = "LOW"
    );

    companion object {
        fun fromModelId(id: String?): UserAiModelOption {
            return entries.firstOrNull { it.modelId == id } ?: FLASH_LITE
        }
    }
}

class UserAiKeyStore(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun hasApiKey(userId: String): Boolean = !getApiKey(userId).isNullOrBlank()

    fun getApiKey(userId: String): String? {
        val stored = prefs.getString(apiKeyPref(userId), null) ?: return null
        return decrypt(stored)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun getMaskedApiKey(userId: String): String? {
        val raw = getApiKey(userId) ?: return null
        return maskApiKey(raw)
    }

    fun getModelOption(userId: String): UserAiModelOption {
        val savedId = prefs.getString(modelPref(userId), null)
        return UserAiModelOption.fromModelId(savedId)
    }

    fun getLastVerifiedLatencyMs(userId: String): Long {
        return prefs.getLong(latencyPref(userId), 0L)
    }

    fun saveCredentials(
        userId: String,
        apiKey: String,
        modelOption: UserAiModelOption,
        verifiedLatencyMs: Long
    ) {
        val cleaned = sanitizeApiKey(apiKey)
        val encoded = encrypt(cleaned)
        prefs.edit()
            .putString(apiKeyPref(userId), encoded)
            .putString(modelPref(userId), modelOption.modelId)
            .putLong(latencyPref(userId), verifiedLatencyMs)
            .apply()
    }

    fun updateModelOnly(userId: String, modelOption: UserAiModelOption) {
        prefs.edit()
            .putString(modelPref(userId), modelOption.modelId)
            .apply()
    }

    fun clearCredentials(userId: String) {
        prefs.edit()
            .remove(apiKeyPref(userId))
            .remove(latencyPref(userId))
            .apply()
    }

    private fun apiKeyPref(userId: String) = "ai_key_$userId"
    private fun modelPref(userId: String) = "ai_model_$userId"
    private fun latencyPref(userId: String) = "ai_latency_$userId"

    private fun getOrCreateSecretKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (e: Exception) {
            Log.w(TAG, "AndroidKeyStore unavailable, using private local storage fallback", e)
            null
        }
    }

    private fun encrypt(plainText: String): String {
        val secretKey = getOrCreateSecretKey()
        if (secretKey != null) {
            try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
                val cipherText = Base64.encodeToString(
                    cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8)),
                    Base64.NO_WRAP
                )
                return "$ENCRYPTED_PREFIX$iv:$cipherText"
            } catch (e: Exception) {
                Log.w(TAG, "AES-GCM encrypt failed, falling back", e)
            }
        }
        val b64 = Base64.encodeToString(plainText.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        return "$PLAIN_FALLBACK_PREFIX$b64"
    }

    private fun decrypt(payload: String): String? {
        return try {
            when {
                payload.startsWith(ENCRYPTED_PREFIX) -> {
                    val rest = payload.removePrefix(ENCRYPTED_PREFIX)
                    val parts = rest.split(":", limit = 2)
                    if (parts.size != 2) return null
                    val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                    val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
                    val secretKey = getOrCreateSecretKey() ?: return null
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
                    String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
                }
                payload.startsWith(PLAIN_FALLBACK_PREFIX) -> {
                    val b64 = payload.removePrefix(PLAIN_FALLBACK_PREFIX)
                    String(Base64.decode(b64, Base64.NO_WRAP), StandardCharsets.UTF_8)
                }
                else -> payload
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decrypt stored AI credential", e)
            null
        }
    }

    companion object {
        private val ENV_PREFIX_REGEX = Regex("^(?:export\\s+)?(?:GEMINI_API_KEY|GOOGLE_API_KEY|API_KEY)\\s*[=:]\\s*", RegexOption.IGNORE_CASE)

        fun sanitizeApiKey(raw: String): String {
            var cleaned = raw.trim()
            cleaned = cleaned.replace(ENV_PREFIX_REGEX, "").trim()
            if (cleaned.startsWith("Bearer ", ignoreCase = true)) {
                cleaned = cleaned.substring(7).trim()
            }
            return cleaned
                .removeSurrounding("\"")
                .removeSurrounding("'")
                .removeSurrounding("`")
                .replace("\\s+".toRegex(), "")
        }

        fun maskApiKey(raw: String): String {
            val cleaned = sanitizeApiKey(raw)
            if (cleaned.length <= 8) return "••••••••"
            return "${cleaned.take(4)}••••••••${cleaned.takeLast(4)}"
        }
    }
}
