package com.novelrealm.mobile.core.data.source.http

import com.novelrealm.mobile.core.data.source.SiteAnswer
import com.novelrealm.mobile.core.data.source.SiteStub
import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareChallengeException
import com.novelrealm.mobile.core.sitenetwork.sites.SiteException
import java.io.IOException
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PAGE = "https://novels.example/novel/1"

private fun failingWith(failure: IOException) = OkHttpClient.Builder()
    .addInterceptor(Interceptor { throw failure })
    .build()

private suspend fun OkHttpClient.failure(): Throwable? =
    runCatching { call(Request.Builder().url(PAGE).build()).close() }.exceptionOrNull()

class HttpCallsTest {

    @Test
    fun aFailureAScreenActsOnReachesTheSourceWithItsType() = runTest {
        val challenge = CloudflareChallengeException(PAGE)

        val failure = failingWith(challenge).failure()

        assertTrue(failure is CloudflareChallengeException)
        assertEquals(PAGE, (failure as? SiteException)?.url)
        assertEquals(1, failure?.suppressed?.size)
    }

    @Test
    fun anyOtherFailureIsAnIOExceptionAroundIt() = runTest {
        val dropped = IOException("connection reset")

        val failure = failingWith(dropped).failure()

        assertTrue(failure is IOException && failure !is SiteException)
        assertTrue(generateSequence(failure) { it.cause }.any { it === dropped })
    }

    @Test
    fun anAnswerOutside2xxIsASiteExceptionNamingTheSite() = runTest {
        val site = SiteStub { SiteAnswer("", code = 503) }

        val failure = site.client.failure() as? HttpException

        assertEquals(503, failure?.code)
        assertEquals("novels.example", failure?.host)
        assertFalse(failure?.url.isNullOrEmpty())
    }

    @Test
    fun aPageOfCloudflareInPlaceOfTheSiteIsAChallengeAndNotAnOrdinaryError() = runTest {
        val blocked = SiteStub { SiteAnswer("<title>Just a moment...</title>", 403, mapOf("Server" to "cloudflare")) }
        val refused = SiteStub { SiteAnswer("", 403, mapOf("Server" to "nginx")) }

        val failures = listOf(blocked, refused).map { it.client.failure() }

        assertTrue(failures[0] is CloudflareChallengeException && failures[1] is HttpException)
    }
}
