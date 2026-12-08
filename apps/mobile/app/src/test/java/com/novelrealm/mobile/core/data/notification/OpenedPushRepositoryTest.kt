package com.novelrealm.mobile.core.data.notification

import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.InMemoryTokenVault
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class OpenedPushRepositoryTest {
    private val session = SessionStore(TokenStore(InMemoryTokenVault()) { InMemorySharedPreferences() })
    private val api = FakeNotificationApi()
    private val repository = OpenedPushRepository(notificationRepository(api), session) { _, _ -> }

    @Test
    fun aMarkTheServerTakesLaterOrRefusesForGoodIsSettledAsThePolicySays() = runTest {
        session.onAuthenticated(TOKEN, PSEUDO, userId = ACCOUNT)

        val settled = listOf(UNAVAILABLE, TIMEOUT, TOO_MANY, NOT_FOUND).associateWith { code ->
            api.onMarkRead = { throw HttpException(Response.error<Unit>(code, "".toResponseBody())) }
            repository.acknowledge(NOTIFICATION, ACCOUNT)
        }

        assertEquals(mapOf(UNAVAILABLE to false, TIMEOUT to false, TOO_MANY to false, NOT_FOUND to true), settled)
    }

    @Test
    fun aMarkWaitsForTheSessionTheServerEndedAndGoesOnceTheAccountIsBack() = runTest {
        val marked = mutableListOf<Long>()
        session.onAuthenticated(TOKEN, PSEUDO, userId = ACCOUNT)
        api.onMarkRead = {
            session.onUnauthorized()

            throw HttpException(Response.error<Unit>(UNAUTHORIZED, "".toResponseBody()))
        }

        val expired = repository.acknowledge(NOTIFICATION, ACCOUNT)
        val signedOut = repository.acknowledge(NOTIFICATION, ACCOUNT)
        session.onAuthenticated(TOKEN, PSEUDO, userId = ACCOUNT)
        api.onMarkRead = { marked += it }

        assertFalse(expired)
        assertFalse(signedOut)
        assertTrue(repository.acknowledge(NOTIFICATION, ACCOUNT))
        assertEquals(listOf(NOTIFICATION), marked)
    }

    private companion object {
        const val TOKEN = "header.payload.signature"
        const val PSEUDO = "Lectrice"
        const val ACCOUNT = 7L
        const val NOTIFICATION = 30L
        const val UNAUTHORIZED = 401
        const val NOT_FOUND = 404
        const val TIMEOUT = 408
        const val TOO_MANY = 429
        const val UNAVAILABLE = 503
    }
}
