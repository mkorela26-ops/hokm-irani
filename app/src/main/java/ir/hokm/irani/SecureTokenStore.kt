package ir.hokm.irani

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal data class StoredSessionTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long,
    val userId: String
)

/** AES-256-GCM token storage backed by a non-exportable Android Keystore key. */
internal class SecureTokenStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences("hokm_secure_session_v1", Context.MODE_PRIVATE)

    @Synchronized
    fun load(): StoredSessionTokens? {
        val ivText = preferences.getString(KEY_IV, null) ?: return null
        val cipherText = preferences.getString(KEY_CIPHER_TEXT, null) ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(TAG_BITS, Base64.decode(ivText, Base64.NO_WRAP))
            )
            val clear = cipher.doFinal(Base64.decode(cipherText, Base64.NO_WRAP))
            val json = JSONObject(String(clear, StandardCharsets.UTF_8))
            StoredSessionTokens(
                accessToken = json.optString("access_token"),
                refreshToken = json.optString("refresh_token"),
                expiresAt = json.optLong("expires_at", 0L),
                userId = json.optString("user_id")
            )
        } catch (_: Exception) {
            // Fail closed if ciphertext is corrupt or restored without its device key.
            preferences.edit().clear().commit()
            null
        }
    }

    @Synchronized
    fun save(tokens: StoredSessionTokens) {
        val json = JSONObject()
            .put("access_token", tokens.accessToken)
            .put("refresh_token", tokens.refreshToken)
            .put("expires_at", tokens.expiresAt)
            .put("user_id", tokens.userId)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(json.toString().toByteArray(StandardCharsets.UTF_8))
        check(
            preferences.edit()
                .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .putString(KEY_CIPHER_TEXT, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .commit()
        ) { "ذخیره امن نشست انجام نشد" }
    }

    @Synchronized
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "hokm_online_session_aes_gcm_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
        const val KEY_IV = "iv"
        const val KEY_CIPHER_TEXT = "ciphertext"
    }
}
