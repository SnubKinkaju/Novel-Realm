package com.novelrealm.mobile.core.data.session

import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.InMemoryTokenVault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOKEN = "header.payload.signature"
private const val PSEUDO = "Lectrice"

class TokenStoreTest {

    private val vault = InMemoryTokenVault()
    private val identity = InMemorySharedPreferences()

    private fun newStore() = TokenStore(vault) { identity }

    @Test
    fun theSignedInMemberIsKnownWithoutOpeningTheVault() {
        newStore().apply { saveSession(TOKEN, PSEUDO); saveUserId(7) }

        val reads = vault.reads
        val store = newStore()

        assertTrue(store.isSignedIn())
        assertEquals(PSEUDO, store.getPseudo())
        assertEquals(7L, store.getUserId())
        assertEquals(reads, vault.reads)
    }

    @Test
    fun anEmptyVaultMeansNobodyIsSignedIn() {
        val store = newStore()

        assertFalse(store.isSignedIn())
        assertNull(store.getUserId())
        assertFalse(store.hasToken())
    }

    @Test
    fun theTokenIsReadFromTheVaultOnceThenServedFromMemory() {
        newStore().saveSession(TOKEN, PSEUDO)

        val store = newStore()

        store.getToken()
        vault.write("changed.elsewhere")

        assertEquals(TOKEN, store.getToken())
    }

    @Test
    fun anAdoptedTokenReplacesTheOneInMemoryAndInTheVault() {
        val store = newStore().apply { saveSession(TOKEN, PSEUDO) }

        store.adoptToken("refreshed.token")

        assertEquals("refreshed.token", store.getToken())
        assertEquals("refreshed.token", newStore().getToken())
        assertEquals(PSEUDO, store.getPseudo())
    }

    @Test
    fun clearingForgetsTheTokenAndWhoWasSignedIn() {
        val store = newStore().apply { saveSession(TOKEN, PSEUDO); saveUserId(7) }

        store.clear()

        assertNull(store.getToken())
        assertFalse(newStore().isSignedIn())
        assertNull(newStore().getUserId())
    }

    @Test
    fun aSignedOutLaunchNeverOpensTheVault() {
        newStore().apply { saveSession(TOKEN, PSEUDO) }.clear()

        val reads = vault.reads

        assertFalse(newStore().isSignedIn())
        assertEquals(reads, vault.reads)
    }
}
