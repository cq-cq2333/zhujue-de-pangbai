package cn.zhujuedepangbai.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 生成 API 配置。Base URL 与模型名明文存应用私有空间；
 * API Key 用 Android Keystore 的 AES/GCM 密钥加密后存储，界面与日志不回显完整 Key。
 */
class ApiSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun baseUrl(): String = prefs.getString(KEY_BASE_URL, null)?.takeIf { it.isNotBlank() }
        ?: ApiProviders.byId(providerId()).baseUrl

    fun model(): String = prefs.getString(KEY_MODEL, null)?.takeIf { it.isNotBlank() }
        ?: ApiProviders.byId(providerId()).defaultModel

    fun providerId(): String = prefs.getString(KEY_PROVIDER, ApiProviders.all.first().id) ?: ApiProviders.all.first().id

    fun apiKey(): String? = prefs.getString(KEY_API_KEY, null)?.let(::decrypt)

    fun save(baseUrl: String, apiKey: String, model: String, providerId: String? = null) {
        val editor = prefs.edit()
            .putString(KEY_BASE_URL, baseUrl.trim())
            .putString(KEY_MODEL, model.trim())
        if (providerId != null) editor.putString(KEY_PROVIDER, providerId)
        if (apiKey.isNotBlank()) {
            editor.putString(KEY_API_KEY, encrypt(apiKey.trim()))
        }
        editor.apply()
    }

    fun isConfigured(): Boolean = baseUrl().isNotBlank() && model().isNotBlank() && !apiKey().isNullOrBlank()

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val cipherText = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return "${Base64.encodeToString(cipher.iv, Base64.NO_WRAP)}:${Base64.encodeToString(cipherText, Base64.NO_WRAP)}"
    }

    private fun decrypt(stored: String): String? = try {
        val (ivPart, textPart) = stored.split(":", limit = 2)
        val iv = Base64.decode(ivPart, Base64.NO_WRAP)
        val text = Base64.decode(textPart, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(text), Charsets.UTF_8)
    } catch (_: Exception) {
        null
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFS_NAME = "api_config"
        const val KEY_BASE_URL = "base_url"
        const val KEY_MODEL = "model"
        const val KEY_PROVIDER = "provider"
        const val KEY_API_KEY = "api_key_encrypted"
        const val KEY_ALIAS = "narrator_api_key"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

