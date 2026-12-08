package com.novelrealm.mobile.core.data.vault

import androidx.core.content.edit
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.SoftwareKey
import java.security.GeneralSecurityException
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOKEN = "header.payload.signature"

class SealedTokenVaultTest {

    private val file = InMemorySharedPreferences()
    private val key = SoftwareKey()

    private fun newVault(key: DeviceKey = this.key) = SealedTokenVault({ file }, key)

    @Test
    fun aWrittenTokenIsReadBackByTheNextLaunch() {
        newVault().write(TOKEN)

        assertEquals(TOKEN, newVault().read())
    }

    @Test
    fun theFileNeverHoldsTheTokenInClear() {
        newVault().write(TOKEN)

        val stored = file.all.values.single().toString()

        assertFalse(stored.contains(TOKEN))
        assertFalse(stored.contains("payload"))
    }

    @Test
    fun anEmptyFileHoldsNoToken() {
        assertNull(newVault().read())
    }

    @Test
    fun aTokenWhoseKeyWasLostIsForgotten() {
        newVault().write(TOKEN)
        key.destroy()

        assertNull(newVault().read())
        assertTrue(file.all.isEmpty())
    }

    @Test
    fun aTamperedSealIsForgottenWithItsKey() {
        newVault().write(TOKEN)
        file.edit { putString("jwt_token", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA") }

        assertNull(newVault().read())
        assertTrue(file.all.isEmpty())
    }

    @Test
    fun aSealMovedUnderAnotherNameDoesNotOpen() {
        val sealed = key.seal(TOKEN.encodeToByteArray(), "user_pseudo".encodeToByteArray())

        file.edit { putString("jwt_token", Base64.getEncoder().encodeToString(sealed)) }

        assertNull(newVault().read())
    }

    @Test
    fun aKeyThatNoLongerSealsIsReplacedByANewOne() {
        var destroyed = 0
        val broken = object : DeviceKey by key {
            override fun seal(plain: ByteArray, context: ByteArray): ByteArray {
                if (destroyed == 0) throw GeneralSecurityException("Key permanently invalidated")

                return key.seal(plain, context)
            }

            override fun destroy() {
                destroyed++
                key.destroy()
            }
        }

        newVault(broken).write(TOKEN)

        assertEquals(1, destroyed)
        assertEquals(TOKEN, newVault().read())
    }

    @Test
    fun clearingForgetsTheToken() {
        val vault = newVault().apply { write(TOKEN) }

        vault.clear()

        assertNull(newVault().read())
    }
}
