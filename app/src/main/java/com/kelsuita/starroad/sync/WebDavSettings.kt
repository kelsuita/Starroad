package com.kelsuita.starroad.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.kelsuita.starroad.data.PreferencesStore
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object WebDavSettings {
    const val DEFAULT_URL = "https://dav.jianguoyun.com/dav/"
    private const val KEY_ALIAS = "starroad_webdav_password"
    private const val PEPPER_PREF_KEY = "app_lock_pepper_enc"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun encryptPassword(password: String): String {
        if (password.isEmpty()) return ""
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(password.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    fun decryptPassword(encrypted: String): String {
        if (encrypted.isEmpty()) return ""
        val bytes = Base64.decode(encrypted, Base64.NO_WRAP)
        require(bytes.size > 12) { "Invalid encrypted secret" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, bytes, 0, 12))
        return cipher.doFinal(bytes, 12, bytes.size - 12).toString(Charsets.UTF_8)
    }

    /** Device-bound 32-byte pepper wrapped by Android Keystore AES-GCM for PBKDF2 hardening. */
    fun pinPepper(context: Context): ByteArray? = runCatching {
        val sp = context.applicationContext.getSharedPreferences(PreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        val existing = sp.getString(PEPPER_PREF_KEY, null)
        if (!existing.isNullOrBlank()) {
            val raw = Base64.decode(decryptPassword(existing), Base64.NO_WRAP)
            if (raw.size == 32) return@runCatching raw
        }
        val created = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val enc = encryptPassword(Base64.encodeToString(created, Base64.NO_WRAP))
        sp.edit().putString(PEPPER_PREF_KEY, enc).apply()
        created
    }.getOrNull()

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
            generateKey()
        }
    }
}
