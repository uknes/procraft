package io.github.artcraftandroid.procraft.gallery.privatevault

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Authentication-bound local vault key. Android never supplies the app with the device
 * credential or fingerprint. Do not silently regenerate a missing key for existing archives.
 * API 30+ is required for combined strong biometric and device credential authorization.
 */
internal object VaultKeys {
    private const val ALIAS = "procraft-full-vault-v1"
    private const val AUTH_SECONDS = 30

    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    fun existing(): SecretKey? = store().getKey(ALIAS, null) as? SecretKey

    @Synchronized
    fun createForNewVault(): SecretKey {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            throw UnsupportedOperationException("Secure vault requires Android 11 or newer")
        }
        existing()?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(true)
                .setUserAuthenticationParameters(
                    AUTH_SECONDS,
                    KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
                )
                .build(),
        )
        return generator.generateKey()
    }
}
