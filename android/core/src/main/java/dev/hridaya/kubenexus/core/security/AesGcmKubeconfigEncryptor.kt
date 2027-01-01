package dev.hridaya.kubenexus.core.security

import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-256-GCM implementation of [KubeconfigEncryptor].
 *
 * Formats encrypted output as `enc:v1:<base64(12_byte_iv + ciphertext_with_tag)>`.
 * Provides authenticated encryption with Associated Data (AEAD) to protect confidentiality
 * and prevent tampering.
 */
open class AesGcmKubeconfigEncryptor(private val keyProvider: () -> SecretKey) :
    KubeconfigEncryptor {

    constructor(secretKey: SecretKey) : this({ secretKey })

    companion object {
        const val ENCRYPTION_PREFIX = "enc:v1:"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_LENGTH_BITS = 256
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val MIN_PAYLOAD_BYTES = GCM_IV_LENGTH_BYTES + (GCM_TAG_LENGTH_BITS / 8)

        /**
         * Utility to generate a new 256-bit AES secret key in memory (e.g. for testing).
         */
        fun generateKey(): SecretKey {
            val keyGen = KeyGenerator.getInstance("AES")
            keyGen.init(KEY_LENGTH_BITS, SecureRandom())
            return keyGen.generateKey()
        }

        private fun encodeBase64(bytes: ByteArray): String =
            Base64.getEncoder().encodeToString(bytes)

        private fun decodeBase64(input: String): ByteArray =
            Base64.getDecoder().decode(input.replace("\\s".toRegex(), ""))
    }

    override fun isEncrypted(text: String): Boolean = text.startsWith(ENCRYPTION_PREFIX)

    override fun encrypt(plainText: String): String {
        if (isEncrypted(plainText)) {
            return plainText
        }
        if (plainText.isBlank()) {
            return plainText
        }

        val secretKey = keyProvider()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)

        val iv = cipher.iv ?: ByteArray(GCM_IV_LENGTH_BYTES).also {
            SecureRandom().nextBytes(it)
        }

        val plainBytes = plainText.toByteArray(Charsets.UTF_8)
        val encryptedBytes = cipher.doFinal(plainBytes)

        val combined = ByteArray(iv.size + encryptedBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encryptedBytes, 0, combined, iv.size, encryptedBytes.size)

        return ENCRYPTION_PREFIX + encodeBase64(combined)
    }

    override fun decrypt(cipherText: String): String {
        if (!isEncrypted(cipherText)) {
            // Legacy plaintext record; return directly without failing
            return cipherText
        }

        val base64Payload = cipherText.removePrefix(ENCRYPTION_PREFIX).trim()
        if (base64Payload.isEmpty()) {
            return ""
        }

        val combinedBytes = unpack(base64Payload)
        return runCatching { open(combinedBytes) }.getOrElse { cause ->
            throw KubeconfigDecryptionException(
                // AEADBadTagException when the key was replaced (the Keystore entry was lost and
                // regenerated) or the payload was altered.
                if (cause is GeneralSecurityException) {
                    "Stored credentials cannot be decrypted with this device's key."
                } else {
                    "The device's key store could not decrypt the stored credentials."
                },
                cause,
            )
        }
    }

    private fun unpack(base64Payload: String): ByteArray {
        val combinedBytes = try {
            decodeBase64(base64Payload)
        } catch (e: IllegalArgumentException) {
            throw KubeconfigDecryptionException("Corrupted base64 encrypted payload.", e)
        }
        if (combinedBytes.size < MIN_PAYLOAD_BYTES) {
            throw KubeconfigDecryptionException("Malformed ciphertext payload: insufficient length.")
        }
        return combinedBytes
    }

    private fun open(combinedBytes: ByteArray): String {
        val iv = combinedBytes.copyOfRange(0, GCM_IV_LENGTH_BYTES)
        val encryptedData = combinedBytes.copyOfRange(GCM_IV_LENGTH_BYTES, combinedBytes.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return String(cipher.doFinal(encryptedData), Charsets.UTF_8)
    }
}
