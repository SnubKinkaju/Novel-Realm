package com.novelrealm.mobile.core.data.session

import androidx.core.content.edit
import com.novelrealm.mobile.core.data.vault.LegacySession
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
    private val legacy = LegacyFile()

    private fun newStore() = TokenStore(vault, legacy) { identity }

    @Test
    fun theSignedInMemberIsKnownWithoutOpeningTheVault() {
        newStore().apply { saveSession(TOKEN, PSEUDO); saveUserId(7) }

        val reads = vault.reads
        val legacyReads = legacy.reads
        val store = newStore()

        assertTrue(store.isSignedIn())
        assertEquals(PSEUDO, store.getPseudo())
        assertEquals(7L, store.getUserId())
        assertEquals(reads, vault.reads)
        assertEquals(legacyReads, legacy.reads)
    }

    @Test
    fun theFirstLaunchAfterTheUpdateTakesTheWholeSessionFromTheLegacyFile() {
        legacy.entries = mapOf("jwt_token" to TOKEN, "user_pseudo" to PSEUDO, "user_id" to 7L)

        val store = newStore()

        assertTrue(store.isSignedIn())
        assertEquals(PSEUDO, store.getPseudo())
        assertEquals(7L, store.getUserId())
        assertEquals(TOKEN, store.getToken())
        assertEquals(TOKEN, vault.read())
        assertNull(legacy.entries)
    }

    @Test
    fun anUpdateKeepsTheMemberSignedInByMovingTheLegacyTokenToTheVault() {
        identity.edit { putBoolean("signed_in", true) }
        legacy.entries = mapOf("jwt_token" to TOKEN)

        assertEquals(TOKEN, newStore().getToken())
        assertEquals(TOKEN, vault.read())
        assertNull(legacy.entries)
        assertEquals(TOKEN, newStore().getToken())
        assertEquals(1, legacy.reads)
    }

    @Test
    fun aTokenAlreadyInTheVaultWinsOverALegacyFileLeftBehind() {
        vault.write("newer.token")
        legacy.entries = mapOf("jwt_token" to TOKEN)

        assertEquals("newer.token", newStore().getToken())
    }

    @Test
    fun aLegacyFileThatNoLongerOpensIsDeletedAndSignsTheMemberOut() {
        legacy.entries = emptyMap()

        val store = newStore()

        assertFalse(store.isSignedIn())
        assertNull(store.getToken())
        assertNull(legacy.entries)
    }

    @Test
    fun signingOutBeforeTheTokenWasReadDeletesTheLegacyFileToo() {
        identity.edit { putBoolean("signed_in", true) }
        legacy.entries = mapOf("jwt_token" to TOKEN)

        newStore().clear()

        assertNull(newStore().getToken())
        assertNull(legacy.entries)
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
        val legacyReads = legacy.reads

        assertFalse(newStore().isSignedIn())
        assertEquals(reads, vault.reads)
        assertEquals(legacyReads, legacy.reads)
    }

    private class LegacyFile : LegacySession {

        var entries: Map<String, Any>? = null
        var reads = 0

        override fun read(): Map<String, Any>? {
            reads++

            return entries
        }

        override fun delete() {
            entries = null
        }
    }
}
