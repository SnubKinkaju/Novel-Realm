package com.novelrealm.mobile.core.data.vault

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ALIAS = "novelrealm_test_key"

class KeystoreKeyTest {

    private val key = KeystoreKey(ALIAS)
    private val plain = "header.payload.signature".encodeToByteArray()
    private val context = "jwt_token".encodeToByteArray()

    @After
    fun forgetTheKey() = key.destroy()

    @Test
    fun aSealOpensWithTheSameKeyAndContext() {
        val sealed = key.seal(plain, context)

        assertArrayEquals(plain, KeystoreKey(ALIAS).open(sealed, context))
    }

    @Test
    fun everySealDrawsItsOwnNonce() {
        val first = key.seal(plain, context)
        val second = key.seal(plain, context)

        assertFalse(first.copyOfRange(0, 12).contentEquals(second.copyOfRange(0, 12)))
    }

    @Test
    fun aSealDoesNotOpenUnderAnotherContext() {
        val sealed = key.seal(plain, context)

        assertTrue(runCatching { key.open(sealed, "user_pseudo".encodeToByteArray()) }.isFailure)
    }

    @Test
    fun aDestroyedKeyOpensNothingAndTheNextSealDrawsANewOne() {
        val sealed = key.seal(plain, context)

        key.destroy()

        assertTrue(runCatching { key.open(sealed, context) }.isFailure)
        assertArrayEquals(plain, key.open(key.seal(plain, context), context))
    }
}
