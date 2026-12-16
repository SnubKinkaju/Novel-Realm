package com.novelrealm.mobile.app.notify.delivery

import com.novelrealm.mobile.core.data.notification.ALL_CHANNELS_ON
import com.novelrealm.mobile.core.data.notification.FakePushDeviceApi
import com.novelrealm.mobile.core.data.notification.FakePushTokenSource
import com.novelrealm.mobile.core.data.notification.PushDeviceRepository
import com.novelrealm.mobile.core.data.notification.PushStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.InMemoryTokenVault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val TOKEN = "header.payload.signature"

class PushSessionTest {

    private val session = SessionStore(TokenStore(InMemoryTokenVault()) { InMemorySharedPreferences() })
    private val api = FakePushDeviceApi()
    private val tokens = FakePushTokenSource()
    private val devices = PushDeviceRepository(api, tokens, PushStore(InMemorySharedPreferences()), appVersion = "dev")
    private var channels = ALL_CHANNELS_ON
    private val sessionChanges = mutableListOf<Boolean>()
    private val pushSession = PushSession(session, devices, { channels }, { sessionChanges += it })

    @Test
    fun aSignInRegistersThePhoneAndASignOutDeletesItsToken() = runTest {
        start(this)

        session.onAuthenticated(TOKEN, "Lectrice")
        session.onLoggedOut()

        assertEquals(1, api.registered.size)
        assertEquals(1, tokens.deletions)
        assertEquals(listOf(false, true, false), sessionChanges)
    }

    @Test
    fun anExpiredSessionDeletesTheTokenToo() = runTest {
        session.onAuthenticated(TOKEN, "Lectrice")
        start(this)

        session.onUnauthorized()

        assertEquals(1, tokens.deletions)
    }

    @Test
    fun aNewTokenIsRegisteredOnlyWhileSignedIn() = runTest {
        pushSession.onNewToken()
        session.onAuthenticated(TOKEN, "Lectrice")
        tokens.token = "token-2"
        pushSession.onNewToken()

        assertEquals(listOf("token-2"), api.registered.map { it.token })
    }

    @Test
    fun aReturnToTheAppTellsTheServerOfAChannelTurnedOff() = runTest {
        session.onAuthenticated(TOKEN, "Lectrice")
        start(this)

        pushSession.onAppVisible()
        channels = ALL_CHANNELS_ON.copy(reactions = false)
        pushSession.onAppVisible()

        assertEquals(listOf(true, false), api.registered.map { it.reactionsEnabled })
    }

    /** Collects the session at once, in the background of the test. */
    private fun start(test: TestScope) {
        val dispatcher = UnconfinedTestDispatcher(test.testScheduler)

        pushSession.start(CoroutineScope(test.backgroundScope.coroutineContext + dispatcher))
    }
}
