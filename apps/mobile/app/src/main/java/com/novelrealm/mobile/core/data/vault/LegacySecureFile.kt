package com.novelrealm.mobile.core.data.vault

import android.content.Context
import android.content.SharedPreferences
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val FILE_NAME = "novelrealm_secure_prefs"
private const val MASTER_KEY_ALIAS = "_androidx_security_master_key_"
private const val NAME_KEYSET = "__androidx_security_crypto_encrypted_prefs_key_keyset__"
private const val VALUE_KEYSET = "__androidx_security_crypto_encrypted_prefs_value_keyset__"
private const val NULL_VALUE = "__NULL__"

private const val TINK_PREFIX: Byte = 1
private const val PREFIX_BYTES = 5
private const val NONCE_BYTES = 12
private const val TAG_BITS = 128
private const val SIV_BYTES = 16
private const val SIV_CLEARED_BYTES = 8
private const val SIV_CLEARED_STEP = 4
private const val SIV_CLEARED_MASK = 0x7f
private const val UNSIGNED_INT = 0xffffffffL
private const val HEX_RADIX = 16

private const val TYPE_STRING = 0
private const val TYPE_LONG = 3
private const val TYPE_BOOLEAN = 5

private const val ENCRYPTED_KEYSET_FIELD = 2
private const val KEYSET_KEY_FIELD = 2
private const val KEY_DATA_FIELD = 1
private const val KEY_ID_FIELD = 3
private const val KEY_DATA_VALUE_FIELD = 2

/**
 * The file in which androidx.security's EncryptedSharedPreferences kept the session before [SealedTokenVault], read
 * without that library, whose every API is deprecated. The format, from security-crypto 1.1.0-alpha06 on Tink 1.8:
 * - two Tink keysets, AES-SIV for the names of the entries and AES-GCM for their values, each stored as a hex
 *   `EncryptedKeyset` under a reserved name, sealed by the Keystore key [MASTER_KEY_ALIAS] with no associated data;
 * - every other entry maps the Base64 AES-SIV encryption of its name to the Base64 AES-GCM encryption of its value,
 *   authenticated with that encrypted name; both start with Tink's prefix, the byte 1 then the id of the key.
 *
 * The authenticated value binds its encrypted name, so the name only needs the counter half of AES-SIV to be read.
 */
class LegacySecureFile internal constructor(
    private val openFile: () -> SharedPreferences,
    private val masterKey: DeviceKey,
    private val deleteFile: () -> Unit,
) : LegacySession {

    constructor(context: Context) : this(
        openFile = { context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE) },
        masterKey = KeystoreKey(MASTER_KEY_ALIAS),
        deleteFile = { context.deleteSharedPreferences(FILE_NAME) },
    )

    override fun read(): Map<String, Any>? {
        val stored = openFile().all

        if (stored.isEmpty()) return null

        return runCatching { decrypt(stored) }.getOrDefault(emptyMap())
    }

    override fun delete() {
        deleteFile()
        masterKey.destroy()
    }

    private fun decrypt(stored: Map<String, *>): Map<String, Any> {
        val names = keyset(stored[NAME_KEYSET])
        val values = keyset(stored[VALUE_KEYSET])
        val entries = stored.filterKeys { it != NAME_KEYSET && it != VALUE_KEYSET }

        return entries.entries.mapNotNull { (sealedName, sealedValue) ->
            val value = (sealedValue as? String)?.let { openValue(values, sealedName, it) }

            value?.let { openName(names, sealedName) to it }
        }.toMap()
    }

    private fun keyset(stored: Any?): Keyset {
        val hex = stored as? String ?: throw GeneralSecurityException("No keyset in the file")
        val encrypted = ProtoReader(hexBytes(hex)).fields().bytes(ENCRYPTED_KEYSET_FIELD)
        val keys = ProtoReader(masterKey.open(encrypted, ByteArray(0))).fields()

        return Keyset(keys.filter { it.first == KEYSET_KEY_FIELD }.associate { keyEntry(it.second) })
    }
}

private class Keyset(private val keys: Map<Long, ByteArray>) {

    fun keyOf(sealed: ByteArray): ByteArray {
        if (sealed.size < PREFIX_BYTES || sealed[0] != TINK_PREFIX) throw GeneralSecurityException("No Tink prefix")

        val id = ByteBuffer.wrap(sealed, 1, PREFIX_BYTES - 1).int.toLong() and UNSIGNED_INT

        return keys[id] ?: throw GeneralSecurityException("No key $id in the keyset")
    }
}

/** The fields of a protobuf message in their order, by number: a Long for a varint, a ByteArray for bytes. */
private class ProtoReader(private val bytes: ByteArray) {

    private var at = 0

    fun fields(): List<Pair<Int, Any>> = buildList {
        while (at < bytes.size) {
            val tag = varint().toInt()

            add((tag ushr WIRE_TYPE_BITS) to field(tag and WIRE_TYPE_MASK))
        }
    }

    private fun field(wireType: Int): Any = when (wireType) {
        WIRE_VARINT -> varint()
        WIRE_BYTES -> {
            val length = varint().toInt()
            val start = at

            at += length
            bytes.copyOfRange(start, at)
        }
        else -> throw GeneralSecurityException("Unexpected protobuf wire type $wireType")
    }

    private fun varint(): Long {
        var value = 0L
        var shift = 0

        do {
            val byte = bytes[at++].toInt()

            value = value or ((byte and VARINT_PAYLOAD).toLong() shl shift)
            shift += VARINT_PAYLOAD_BITS
        } while (byte and VARINT_MORE != 0)

        return value
    }

    private companion object {
        const val WIRE_TYPE_BITS = 3
        const val WIRE_TYPE_MASK = 7
        const val WIRE_VARINT = 0
        const val WIRE_BYTES = 2
        const val VARINT_PAYLOAD = 0x7f
        const val VARINT_PAYLOAD_BITS = 7
        const val VARINT_MORE = 0x80
    }
}

private fun List<Pair<Int, Any>>.bytes(number: Int): ByteArray =
    firstNotNullOfOrNull { (field, value) -> (value as? ByteArray).takeIf { field == number } }
        ?: throw GeneralSecurityException("No field $number")

// A Key holds its id and a KeyData, whose value is the serialized key: its only bytes field is the key material.
private fun keyEntry(key: Any): Pair<Long, ByteArray> {
    val fields = ProtoReader(key as? ByteArray ?: ByteArray(0)).fields()
    val id = fields.firstNotNullOfOrNull { (field, value) -> (value as? Long).takeIf { field == KEY_ID_FIELD } }
    val keyData = ProtoReader(fields.bytes(KEY_DATA_FIELD)).fields()
    val material = ProtoReader(keyData.bytes(KEY_DATA_VALUE_FIELD)).fields().firstNotNullOf { it.second as? ByteArray }

    return (id ?: throw GeneralSecurityException("A key has no id")) to material
}

// RFC 5297: the second half of the key runs AES-CTR from the synthetic IV, with the top bit of its last two 32-bit
// words cleared.
private fun openName(names: Keyset, sealedName: String): String {
    val sealed = Base64.getDecoder().decode(sealedName)
    val key = names.keyOf(sealed)
    val counter = sealed.copyOfRange(PREFIX_BYTES, PREFIX_BYTES + SIV_BYTES)
    val cipher = Cipher.getInstance("AES/CTR/NoPadding")

    for (index in SIV_CLEARED_BYTES until SIV_BYTES step SIV_CLEARED_STEP) {
        counter[index] = (counter[index].toInt() and SIV_CLEARED_MASK).toByte()
    }

    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, key.size / 2, key.size / 2, "AES"), IvParameterSpec(counter))

    return cipher.doFinal(sealed, PREFIX_BYTES + SIV_BYTES, sealed.size - PREFIX_BYTES - SIV_BYTES).decodeToString()
}

private fun openValue(values: Keyset, sealedName: String, sealedValue: String): Any? {
    val sealed = Base64.getDecoder().decode(sealedValue)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")

    cipher.init(
        Cipher.DECRYPT_MODE,
        SecretKeySpec(values.keyOf(sealed), "AES"),
        GCMParameterSpec(TAG_BITS, sealed, PREFIX_BYTES, NONCE_BYTES),
    )

    cipher.updateAAD(sealedName.encodeToByteArray())

    return decodeValue(cipher.doFinal(sealed, PREFIX_BYTES + NONCE_BYTES, sealed.size - PREFIX_BYTES - NONCE_BYTES))
}

// The id of the value's type, then the value as a ByteBuffer writes it. Only the types the session used are read.
private fun decodeValue(plain: ByteArray): Any? {
    val buffer = ByteBuffer.wrap(plain)

    return when (buffer.int) {
        TYPE_STRING -> ByteArray(buffer.int).also { buffer.get(it) }.decodeToString().takeIf { it != NULL_VALUE }
        TYPE_LONG -> buffer.long
        TYPE_BOOLEAN -> buffer.get() != 0.toByte()
        else -> null
    }
}

private fun hexBytes(hex: String): ByteArray =
    ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(HEX_RADIX).toByte() }
