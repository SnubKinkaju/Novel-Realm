package com.novelrealm.mobile.core.data.vault

import androidx.core.content.edit
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.SoftwareKey
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOKEN = "header.payload.signature"
private const val NAME_KEYSET = "__androidx_security_crypto_encrypted_prefs_key_keyset__"
private const val VALUE_KEYSET = "__androidx_security_crypto_encrypted_prefs_value_keyset__"
private const val NAME_KEY_ID = 0x9d6c27a1L
private const val VALUE_KEY_ID = 0x1c9fb716L

/**
 * The file is written here as security-crypto 1.1.0-alpha06 writes it, with an in-memory key standing for the master
 * key of the Keystore. The emulator check of the lot, a release of the previous version updated in place, proved the
 * reader on a file the library itself wrote.
 */
class LegacySecureFileTest {

    private val file = InMemorySharedPreferences()
    private val masterKey = SoftwareKey()
    private val nameKey = ByteArray(64).also(SecureRandom()::nextBytes)
    private val valueKey = ByteArray(32).also(SecureRandom()::nextBytes)
    private var deletions = 0

    private fun legacyFile() = LegacySecureFile({ file }, masterKey) {
        deletions++
        file.edit { clear() }
    }

    @Test
    fun theSessionOfTheLibraryIsReadBackByName() {
        writeLegacyFile(
            "jwt_token" to string(TOKEN),
            "user_pseudo" to string("Lectrice"),
            "user_id" to long(7),
            "signed_in" to boolean(true),
        )

        val session = legacyFile().read()

        assertEquals(
            mapOf("jwt_token" to TOKEN, "user_pseudo" to "Lectrice", "user_id" to 7L, "signed_in" to true),
            session,
        )
    }

    @Test
    fun noFileMeansNoLegacySession() {
        assertNull(legacyFile().read())
    }

    @Test
    fun aFileWhoseMasterKeyWasLostReadsAsEmpty() {
        writeLegacyFile("jwt_token" to string(TOKEN))
        masterKey.destroy()

        assertEquals(emptyMap<String, Any>(), legacyFile().read())
    }

    @Test
    fun aTamperedValueReadsAsEmpty() {
        writeLegacyFile("jwt_token" to string(TOKEN))

        val (name, value) = file.all.entries.single { it.key != NAME_KEYSET && it.key != VALUE_KEYSET }
        val tampered = Base64.getDecoder().decode(value.toString()).also { it[it.size - 1] = (it.last() + 1).toByte() }

        file.edit { putString(name, Base64.getEncoder().encodeToString(tampered)) }

        assertEquals(emptyMap<String, Any>(), legacyFile().read())
    }

    @Test
    fun deletingRemovesTheFileAndTheMasterKey() {
        writeLegacyFile("jwt_token" to string(TOKEN))

        legacyFile().delete()

        assertEquals(1, deletions)
        assertTrue(file.all.isEmpty())
        assertTrue(runCatching { masterKey.open(ByteArray(32), ByteArray(0)) }.isFailure)
    }

    private fun writeLegacyFile(vararg entries: Pair<String, ByteArray>) = file.edit {
        putString(NAME_KEYSET, encryptedKeyset(NAME_KEY_ID, "AesSivKey", proto(2, nameKey)))
        putString(VALUE_KEYSET, encryptedKeyset(VALUE_KEY_ID, "AesGcmKey", proto(3, valueKey)))

        entries.forEach { (name, plain) ->
            val sealedName = Base64.getEncoder().encodeToString(sealName(name))

            putString(sealedName, Base64.getEncoder().encodeToString(sealValue(plain, sealedName)))
        }
    }

    private fun encryptedKeyset(id: Long, type: String, keyProto: ByteArray): String {
        val keyData = proto(1, "type.googleapis.com/google.crypto.tink.$type".encodeToByteArray()) + proto(2, keyProto)
        val key = proto(1, keyData) + varint(2, 1) + varint(3, id) + varint(4, 1)
        val keyset = varint(1, id) + proto(2, key)
        val encrypted = proto(2, masterKey.seal(keyset, ByteArray(0))) + proto(3, varint(1, id))

        return encrypted.joinToString("") { "%02x".format(it) }
    }

    // AES-SIV: a synthetic IV, which the reader does not check, then the name under AES-CTR with the second half key.
    private fun sealName(name: String): ByteArray {
        val siv = ByteArray(16).also(SecureRandom()::nextBytes)
        val counter = siv.copyOf().also {
            it[8] = (it[8].toInt() and 0x7f).toByte()
            it[12] = (it[12].toInt() and 0x7f).toByte()
        }

        val cipher = Cipher.getInstance("AES/CTR/NoPadding")

        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(nameKey, 32, 32, "AES"), IvParameterSpec(counter))

        return prefix(NAME_KEY_ID) + siv + cipher.doFinal(name.encodeToByteArray())
    }

    private fun sealValue(plain: ByteArray, sealedName: String): ByteArray {
        val nonce = ByteArray(12).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")

        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(valueKey, "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(sealedName.encodeToByteArray())

        return prefix(VALUE_KEY_ID) + nonce + cipher.doFinal(plain)
    }

    private fun prefix(id: Long) = byteArrayOf(1) + ByteBuffer.allocate(4).putInt(id.toInt()).array()

    private fun string(value: String): ByteArray {
        val bytes = value.encodeToByteArray()

        return ByteBuffer.allocate(8 + bytes.size).putInt(0).putInt(bytes.size).put(bytes).array()
    }

    private fun long(value: Long) = ByteBuffer.allocate(12).putInt(3).putLong(value).array()

    private fun boolean(value: Boolean) = ByteBuffer.allocate(5).putInt(5).put(if (value) 1 else 0).array()

    private fun proto(field: Int, bytes: ByteArray) =
        varintBytes(field.toLong() shl 3 or 2) + varintBytes(bytes.size.toLong()) + bytes

    private fun varint(field: Int, value: Long) = varintBytes(field.toLong() shl 3) + varintBytes(value)

    private fun varintBytes(value: Long): ByteArray {
        val out = ByteArrayOutputStream()
        var rest = value

        while (rest >= 0x80) {
            out.write((rest and 0x7f or 0x80).toInt())
            rest = rest ushr 7
        }

        out.write(rest.toInt())

        return out.toByteArray()
    }
}
