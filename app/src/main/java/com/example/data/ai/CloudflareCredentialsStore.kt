package com.example.data.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class CredentialSource {
    LOCAL_DEVICE,
    BUILD_CONFIG,
    NONE
}

data class CredentialStatus(
    val source: CredentialSource,
    val localAccountId: String,
    val hasLocalToken: Boolean,
    val hasBuildConfigFallback: Boolean
) {
    val isConfigured: Boolean
        get() = source != CredentialSource.NONE
}

class CloudflareCredentialsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _status = MutableStateFlow(computeStatus())
    val status: StateFlow<CredentialStatus> = _status.asStateFlow()

    val isConfigured: Boolean
        get() = _status.value.isConfigured

    fun resolveCredentials(): Pair<String, String> {
        val localAcc = prefs.getString(KEY_ACCOUNT_ID, "").orEmpty().trim()
        val localTok = readDecryptedToken().trim()
        if (isUsable(localAcc) && isUsable(localTok)) {
            return localAcc to localTok
        }

        val buildAcc = BuildConfig.CLOUDFLARE_ACCOUNT_ID.trim()
        val buildTok = BuildConfig.CLOUDFLARE_API_TOKEN.trim()
        if (isUsable(buildAcc) && isUsable(buildTok)) {
            return buildAcc to buildTok
        }

        return "" to ""
    }

    fun getLocalAccountId(): String = prefs.getString(KEY_ACCOUNT_ID, "").orEmpty().trim()

    fun getLocalToken(): String = readDecryptedToken().trim()

    fun saveCredentials(accountId: String, apiToken: String): Result<Unit> {
        val cleanAcc = accountId.trim()
        val cleanTok = apiToken.trim()
        if (cleanAcc.isEmpty() || cleanTok.isEmpty()) {
            return Result.failure(IllegalArgumentException("Preencha o Account ID e o API Token."))
        }
        return runCatching {
            val encrypted = encrypt(cleanTok)
            prefs.edit()
                .putString(KEY_ACCOUNT_ID, cleanAcc)
                .putString(KEY_API_TOKEN_ENC, encrypted)
                .remove(KEY_API_TOKEN_PLAIN)
                .apply()
            _status.value = computeStatus()
        }
    }

    fun clearLocalCredentials() {
        prefs.edit()
            .remove(KEY_ACCOUNT_ID)
            .remove(KEY_API_TOKEN_ENC)
            .remove(KEY_API_TOKEN_PLAIN)
            .apply()
        _status.value = computeStatus()
    }

    private fun computeStatus(): CredentialStatus {
        val localAcc = prefs.getString(KEY_ACCOUNT_ID, "").orEmpty().trim()
        val localTok = readDecryptedToken().trim()
        val hasLocal = isUsable(localAcc) && isUsable(localTok)

        val buildAcc = BuildConfig.CLOUDFLARE_ACCOUNT_ID.trim()
        val buildTok = BuildConfig.CLOUDFLARE_API_TOKEN.trim()
        val hasBuild = isUsable(buildAcc) && isUsable(buildTok)

        val source = when {
            hasLocal -> CredentialSource.LOCAL_DEVICE
            hasBuild -> CredentialSource.BUILD_CONFIG
            else -> CredentialSource.NONE
        }

        return CredentialStatus(
            source = source,
            localAccountId = localAcc,
            hasLocalToken = isUsable(localTok),
            hasBuildConfigFallback = hasBuild
        )
    }

    private fun isUsable(value: String): Boolean {
        return value.isNotBlank() && !value.startsWith("YOUR_")
    }

    private fun getOrCreateKey(): SecretKey {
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

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return "$ivB64:$dataB64"
    }

    private fun readDecryptedToken(): String {
        val packed = prefs.getString(KEY_API_TOKEN_ENC, null)
        if (!packed.isNullOrBlank()) {
            return runCatching {
                val parts = packed.split(":")
                if (parts.size != 2) return ""
                val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                val data = Base64.decode(parts[1], Base64.NO_WRAP)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
                String(cipher.doFinal(data), Charsets.UTF_8)
            }.getOrDefault("")
        }
        return prefs.getString(KEY_API_TOKEN_PLAIN, "").orEmpty()
    }

    companion object {
        const val PREFS_NAME = "spriteforge_credentials"
        private const val KEY_ACCOUNT_ID = "cf_account_id"
        private const val KEY_API_TOKEN_ENC = "cf_api_token_enc"
        private const val KEY_API_TOKEN_PLAIN = "cf_api_token"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "spriteforge_cf_token_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
