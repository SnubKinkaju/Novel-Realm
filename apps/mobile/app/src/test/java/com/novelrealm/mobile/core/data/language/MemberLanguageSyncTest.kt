package com.novelrealm.mobile.core.data.language

import com.novelrealm.mobile.core.data.account.FakeProfileApi
import com.novelrealm.mobile.core.data.account.user
import com.novelrealm.mobile.core.data.account.userRepository
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.InMemoryTokenVault
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MemberLanguageSyncTest {
    private val session = SessionStore(TokenStore(InMemoryTokenVault()) { InMemorySharedPreferences() })
    private val language = MutableStateFlow("fr")
    private var profile = user(1L, "Lia")
    private val writes = mutableListOf<String>()
    private val api = FakeProfileApi().apply {
        onMe = { profile }
        onUpdateMe = { request ->
            writes += requireNotNull(request.language)
            profile = profile.copy(language = request.language)
            profile
        }
    }

    @Test
    fun signInAndChoiceChangesSynchronizeOnlyAChangedLanguage() = runTest {
        observe()
        language.value = "en"
        runCurrent()
        assertEquals(emptyList<String>(), writes)

        signIn()
        language.value = "fr"
        runCurrent()
        language.value = "fr"
        runCurrent()
        assertEquals(listOf("en", "fr"), writes)

        session.onLoggedOut()
        language.value = "en"
        runCurrent()
        assertEquals("fr", profile.language)
        signIn()
        assertEquals(listOf("en", "fr", "en"), writes)
    }

    @Test
    fun aRestoredSessionComparesWithTheServerAndRetriesAFailedWriteOnNextStart() = runTest {
        val update = api.onUpdateMe
        var attempts = 0
        api.onUpdateMe = { attempts++; throw IOException("offline") }
        signIn()
        observe()
        assertEquals(1, attempts)
        assertEquals(null, profile.language)

        api.onUpdateMe = update
        signIn()
        assertEquals(listOf("fr"), writes)
        signIn()
        assertEquals(listOf("fr"), writes)
    }

    @Test
    fun aFailedProfileReadWaitsForAnotherSession() = runTest {
        api.onMe = { throw IOException("offline") }
        observe()
        signIn()
        assertEquals(emptyList<String>(), writes)

        api.onMe = { profile }
        signIn()
        assertEquals(listOf("fr"), writes)
    }

    @Test
    fun aChoiceDuringAWriteTakesEffectAfterItAndSignOutCancelsAPendingRead() = runTest {
        val update = api.onUpdateMe
        val writing = CompletableDeferred<Unit>()
        api.onUpdateMe = { writing.await(); update(it) }
        observe()
        signIn()
        language.value = "en"
        writing.complete(Unit)
        runCurrent()
        assertEquals(listOf("fr", "en"), writes)

        val reading = CompletableDeferred<Unit>()
        api.onMe = { reading.await(); profile }
        language.value = "fr"
        runCurrent()
        session.onLoggedOut()
        reading.complete(Unit)
        runCurrent()
        assertEquals("en", profile.language)
    }

    private fun TestScope.observe() {
        val users = userRepository(api)
        session.register(MemberLanguageSync(backgroundScope, language, users::syncLanguage))
        runCurrent()
    }

    private fun TestScope.signIn() {
        session.onAuthenticated("session", profile.pseudo, profile.id)
        runCurrent()
    }
}
