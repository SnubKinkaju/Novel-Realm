package com.novelrealm.mobile.testing

import com.novelrealm.mobile.core.data.vault.DeviceKey
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KEY_BITS = 256
private const val NONCE_BYTES = 12
private const val TAG_BITS = 128

/**
 * An AES-GCM key held in memory, which the JVM tests use in place of the Android Keystore: created at the first seal,
 * it seals as the Keystore key does, the nonce followed by the ciphertext and its tag.
 */
class SoftwareKey : DeviceKey {

    private var key: SecretKey? = null

    override fun seal(plain: ByteArray, context: ByteArray): ByteArray {
        val nonce = ByteArray(NONCE_BYTES).also(SecureRandom()::nextBytes)
        val secret = key ?: KeyGenerator.getInstance("AES").apply { init(KEY_BITS) }.generateKey().also { key = it }

        return nonce + cipher(Cipher.ENCRYPT_MODE, secret, nonce, context).doFinal(plain)
    }

    override fun open(sealed: ByteArray, context: ByteArray): ByteArray {
        val secret = key ?: throw GeneralSecurityException("No key")
        val nonce = sealed.copyOfRange(0, NONCE_BYTES)

        val cipher = cipher(Cipher.DECRYPT_MODE, secret, nonce, context)

        return cipher.doFinal(sealed, NONCE_BYTES, sealed.size - NONCE_BYTES)
    }

    override fun destroy() {
        key = null
    }

    private fun cipher(mode: Int, secret: SecretKey, nonce: ByteArray, context: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, secret, GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(context)
        }
}
