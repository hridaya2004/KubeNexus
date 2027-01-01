package dev.hridaya.kubenexus.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dev.hridaya.kubenexus.core.security.AesGcmKubeconfigEncryptor
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.inject.Inject

/**
 * Android Keystore-backed implementation of [KubeconfigEncryptor].
 *
 * Persists the AES-256 key inside hardware-backed Android KeyStore (TEE / StrongBox when available).
 */
internal class AndroidKeystoreKubeconfigEncryptor @Inject constructor() : AesGcmKubeconfigEncryptor(
    keyProvider = {
        getOrCreateSecretKey(DEFAULT_KEY_ALIAS, ANDROID_KEYSTORE_PROVIDER)
    },
) {

    companion object {
        const val DEFAULT_KEY_ALIAS = "kubenexus_kubeconfig_master_key"
        const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_LENGTH_BITS = 256

        @Synchronized
        fun getOrCreateSecretKey(
            alias: String = DEFAULT_KEY_ALIAS,
            provider: String = ANDROID_KEYSTORE_PROVIDER,
        ): SecretKey {
            val keyStore = KeyStore.getInstance(provider).apply { load(null) }
            // Not every device has the StrongBox security chip; the others keep the key in the TEE.
            return existingKey(keyStore, alias)
                ?: runCatching { generateKey(alias, provider, useStrongBox = true) }
                    .getOrElse { generateKey(alias, provider, useStrongBox = false) }
        }

        private fun existingKey(keyStore: KeyStore, alias: String): SecretKey? =
            (keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.secretKey
                ?: keyStore.getKey(alias, null) as? SecretKey

        private fun generateKey(alias: String, provider: String, useStrongBox: Boolean): SecretKey {
            val spec = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_LENGTH_BITS)
                .setRandomizedEncryptionRequired(true)
                .setIsStrongBoxBacked(useStrongBox)
                .build()
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, provider)
                .apply { init(spec) }
                .generateKey()
        }
    }
}
