package com.novelrealm.mobile.core.data.session

import androidx.core.content.edit
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOKEN = "header.payload.signature"
private const val PSEUDO = "Lectrice"

class TokenStoreTest {

    private val secure = InMemorySharedPreferences()
    private val identity = InMemorySharedPreferences()
    private var secureOpenings = 0

    private fun newStore() = TokenStore(openSecure = { secureOpenings++; secure }, openIdentity = { identity })

    @Test
    fun theSignedInMemberIsKnownWithoutOpeningTheEncryptedFile() {
        newStore().apply { saveSession(TOKEN, PSEUDO); saveUserId(7) }
        secureOpenings = 0

        val store = newStore()

        assertTrue(store.isSignedIn())
        assertEquals(PSEUDO, store.getPseudo())
        assertEquals(7L, store.getUserId())
        assertEquals(0, secureOpenings)
    }

    @Test
    fun theFirstLaunchAfterTheUpdateTakesTheSessionFromTheEncryptedFile() {
        secure.edit {
            putString("jwt_token", TOKEN)
            putString("user_pseudo", PSEUDO)
            putLong("user_id", 7)
        }

        val store = newStore()

        assertTrue(store.isSignedIn())
        assertEquals(PSEUDO, store.getPseudo())
        assertEquals(7L, store.getUserId())
        assertEquals(TOKEN, store.getToken())
    }

    @Test
    fun anEmptyEncryptedFileMeansNobodyIsSignedIn() {
        val store = newStore()

        assertFalse(store.isSignedIn())
        assertNull(store.getUserId())
        assertFalse(store.hasToken())
    }

    @Test
    fun theTokenIsReadFromTheFileOnceThenServedFromMemory() {
        newStore().saveSession(TOKEN, PSEUDO)

        val store = newStore()

        store.getToken()
        secure.edit { putString("jwt_token", "changed.elsewhere") }

        assertEquals(TOKEN, store.getToken())
    }

    @Test
    fun anAdoptedTokenReplacesTheOneInMemoryAndOnTheDisk() {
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
    fun aSignedOutLaunchNeverOpensTheEncryptedFile() {
        newStore().apply { saveSession(TOKEN, PSEUDO) }.clear()
        secureOpenings = 0

        assertFalse(newStore().isSignedIn())
        assertEquals(0, secureOpenings)
    }
}
