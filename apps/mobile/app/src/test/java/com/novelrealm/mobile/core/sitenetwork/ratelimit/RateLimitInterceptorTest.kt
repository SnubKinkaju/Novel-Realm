package com.novelrealm.mobile.core.sitenetwork.ratelimit

import com.novelrealm.mobile.core.sitenetwork.sites.SiteRateLimitedException
import kotlin.time.Duration.Companion.seconds
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.BufferedSink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TIMEOUT_MILLIS = 5_000L

private val Page = Request.Builder().url("https://novels.example/novel/1").build()

/** A site that answers each request with the next of [answers], the last one over and over. */
private class FakeSite(private vararg val answers: Pair<Int, String?>) : Interceptor {
    var calls = 0
        private set

    override fun intercept(chain: Interceptor.Chain): Response {
        val (code, retryAfter) = answers[minOf(calls, answers.lastIndex)]

        calls++

        return answer(chain.request(), code, retryAfter, cached = false)
    }
}

private fun answer(request: Request, code: Int, retryAfter: String? = null, cached: Boolean = false): Response {
    val builder = Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("")
        .body("".toResponseBody())

    retryAfter?.let { builder.header("Retry-After", it) }

    if (!cached) {
        builder.networkResponse(Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("")
            .build())
    }

    return builder.build()
}

// SystemClock, the clock of the app, has no body outside Android.
private fun realLimits() = HostRateLimits { System.nanoTime() / 1_000_000 }

private fun client(limits: HostRateLimits, site: Interceptor) =
    OkHttpClient.Builder().addInterceptor(RateLimitInterceptor(limits)).addInterceptor(site).build()

private fun OkHttpClient.fetch(request: Request = Page): Result<Int> =
    runCatching { newCall(request).execute().use { it.code } }

class RateLimitInterceptorTest {

    @Test(timeout = TIMEOUT_MILLIS)
    fun anAnswerFromTheCacheGivesItsStartBackToTheBudgetOfTheHost() {
        val limits = HostRateLimits { 0L }
        var cached = true
        val site = Interceptor { chain -> answer(chain.request(), 200, cached = cached).also { cached = false } }
        val client = client(limits, site)

        limits.limit("novels.example", RateLimit(1, 10.seconds))

        assertEquals(200, client.fetch().getOrThrow())
        assertEquals(200, client.fetch().getOrThrow())
    }

    @Test(timeout = TIMEOUT_MILLIS)
    fun a429IsSentAgainOnceThePauseTheHostAskedForIsOver() {
        val site = FakeSite(429 to "0", 200 to null)

        assertEquals(200, client(realLimits(), site).fetch().getOrThrow())
        assertEquals(2, site.calls)
    }

    @Test(timeout = TIMEOUT_MILLIS)
    fun aThird429FailsWithTheSiteAndThePause() {
        val site = FakeSite(429 to "0")
        val failure = client(realLimits(), site).fetch().exceptionOrNull() as? SiteRateLimitedException

        assertEquals(3, site.calls)
        assertEquals("novels.example", failure?.host)
        assertEquals(Page.url.toString(), failure?.url)
        assertEquals(0.seconds, failure?.retryAfter)
    }

    @Test(timeout = TIMEOUT_MILLIS)
    fun aPauseTooLongToWaitForFailsAtOnceAndHoldsEveryRequestToTheHost() {
        val site = FakeSite(429 to "120", 200 to null)
        val client = client(realLimits(), site)
        val first = client.fetch().exceptionOrNull() as? SiteRateLimitedException
        val second = client.fetch().exceptionOrNull() as? SiteRateLimitedException
        val elsewhere = client.fetch(Request.Builder().url("https://other.example/").build())

        assertTrue(checkNotNull(first?.retryAfter) in 119.seconds..120.seconds)
        assertTrue(checkNotNull(second?.retryAfter) in 1.seconds..120.seconds)
        assertEquals(200, elsewhere.getOrThrow())
        assertEquals(2, site.calls)
    }

    @Test(timeout = TIMEOUT_MILLIS)
    fun aRequestWhoseBodyCannotBeSentTwiceFailsOnItsFirst429() {
        val site = FakeSite(429 to "0", 200 to null)
        val stream = object : RequestBody() {
            override fun contentType(): MediaType? = null

            override fun writeTo(sink: BufferedSink) = Unit

            override fun isOneShot(): Boolean = true
        }

        val post = Page.newBuilder().post(stream).build()

        assertTrue(client(realLimits(), site).fetch(post).exceptionOrNull() is SiteRateLimitedException)
        assertEquals(1, site.calls)
    }
}
