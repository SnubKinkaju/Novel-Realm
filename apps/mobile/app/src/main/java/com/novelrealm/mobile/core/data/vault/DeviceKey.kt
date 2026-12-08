package com.novelrealm.mobile.core.data.vault

/**
 * An AES-GCM key that never leaves the device. A sealed value is the 12-byte nonce followed by the ciphertext and its
 * tag, the layout Tink's Android Keystore AEAD also writes, so that one key type opens the files of both.
 */
interface DeviceKey {

    /** Throws when the key cannot be used, such as a Keystore that lost it after a restore on another device. */
    fun seal(plain: ByteArray, context: ByteArray): ByteArray

    /** Throws when [sealed] was not sealed by this key with this [context]. */
    fun open(sealed: ByteArray, context: ByteArray): ByteArray

    fun destroy()
}
