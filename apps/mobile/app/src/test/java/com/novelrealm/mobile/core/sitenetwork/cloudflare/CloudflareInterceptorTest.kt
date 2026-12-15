package com.novelrealm.mobile.core.sitenetwork.cloudflare

import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareChallengeException
import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareSolveException
import com.novelrealm.mobile.core.sitenetwork.sites.UserAgentInterceptor
import com.novelrealm.mobile.core.sitenetwork.webview.AndroidCookieJar
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import okhttp3.Cookie
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.brotli.BrotliInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val TIMEOUT_MILLIS = 10_000L

private val Page = Request.Builder().url("https://novels.example/novel/1").build()

/** The WebView of the tests: it earns the clearance in the shared cookies, or fails as it is told to. */
private class FakeSolver(private val cookies: AndroidCookieJar, private val failure: Throwable? = null) :
    ChallengeSolver {
    val solves = AtomicInteger()
    var clearanceAtSolve: String? = "unset"
    var headersAtSolve: Map<String, String> = emptyMap()
    var available = true

    override fun prepare(): Boolean = available

    override fun solve(request: Request, clearance: String?) {
        solves.incrementAndGet()
        clearanceAtSolve = cookies.clearance(request.url)
        headersAtSolve = challengeHeaders(request)
        failure?.let { throw it }
        cookies.saveFromResponse(request.url, listOfNotNull(Cookie.parse(request.url, "cf_clearance=solved")))
    }
}

/** A site behind Cloudflare: a challenge until the request carries the clearance the solver earns, then the page. */
private class ProtectedSite(private val cookies: AndroidCookieJar, private val server: String = "cloudflare") :
    Interceptor {
    var barrier: CyclicBarrier? = null

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val cleared = cookies.clearance(request.url) == "solved"

        if (!cleared) barrier?.await(TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)

        val builder = Response.Builder().request(request).protocol(Protocol.HTTP_1_1).message("")
            .body("".toResponseBody())

        return if (cleared) {
            builder.code(200).build()
        } else {
            builder.code(403).header(MITIGATED_HEADER, CHALLENGE).header("Server", server).build()
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class CloudflareInterceptorTest {

    private val cookies = AndroidCookieJar().also { it.removeAll() }

    private fun client(solver: FakeSolver, site: Interceptor = ProtectedSite(cookies)) = OkHttpClient.Builder()
        .addInterceptor(CloudflareInterceptor(cookies, solver))
        .addInterceptor(site)
        .build()

    private fun OkHttpClient.fetch(): Result<Int> = runCatching { newCall(Page).execute().use { it.code } }

    @Test
    fun aChallengeIsSolvedWithoutTheOldClearanceAndTheRequestLeavesAgainWithTheNewOne() {
        cookies.saveFromResponse(Page.url, listOfNotNull(Cookie.parse(Page.url, "cf_clearance=expired")))

        val solver = FakeSolver(cookies)

        assertEquals(200, client(solver).fetch().getOrThrow())
        assertEquals(1, solver.solves.get())
        assertTrue(solver.clearanceAtSolve.isNullOrBlank())
    }

    @Test
    fun anAnswerOtherThanACloudflareChallengeIsLeftAsItIs() {
        val solver = FakeSolver(cookies)

        assertEquals(403, client(solver, ProtectedSite(cookies, server = "nginx")).fetch().getOrThrow())
        assertEquals(0, solver.solves.get())
    }

    @Test(timeout = TIMEOUT_MILLIS)
    fun requestsMeetingTheSameChallengeWaitForASingleSolve() {
        val solver = FakeSolver(cookies)
        val site = ProtectedSite(cookies).also { it.barrier = CyclicBarrier(2) }
        val client = client(solver, site)
        val pool = Executors.newFixedThreadPool(2)
        val codes = List(2) { pool.submit<Int> { client.fetch().getOrThrow() } }.map { it.get() }

        pool.shutdown()

        assertEquals(listOf(200, 200), codes)
        assertEquals(1, solver.solves.get())
    }

    @Test
    fun aDeviceWithoutAWebViewFailsWithTheAddress() {
        val solver = FakeSolver(cookies).also { it.available = false }
        val failure = client(solver).fetch().exceptionOrNull() as? CloudflareSolveException

        assertEquals(CloudflareSolveException.Reason.WEBVIEW_MISSING, failure?.reason)
        assertEquals("novels.example", failure?.host)
        assertEquals(0, solver.solves.get())
    }

    @Test
    fun anInteractiveChallengeReachesTheCallerAsItIs() {
        val solver = FakeSolver(cookies, CloudflareChallengeException(Page.url.toString()))
        val failure = client(solver).fetch().exceptionOrNull()

        assertTrue(failure is CloudflareChallengeException)
        assertEquals(Page.url.toString(), (failure as? CloudflareChallengeException)?.url)
    }

    @Test
    fun anyOtherFailureOfTheWebViewBecomesAFailedSolve() {
        val crash = IllegalStateException("renderer")
        val failure = client(FakeSolver(cookies, crash)).fetch().exceptionOrNull() as? CloudflareSolveException

        assertEquals(CloudflareSolveException.Reason.FAILED, failure?.reason)
        assertEquals(crash, failure?.cause)
    }

    @Test
    fun theWebViewMeetsTheChallengeWithTheHeadersOfTheSourceButNotTheEncodingsOfOkHttp() {
        val solver = FakeSolver(cookies)
        val client = OkHttpClient.Builder()
            .addInterceptor(UserAgentInterceptor { "Site agent" })
            .addInterceptor(BrotliInterceptor)
            .addInterceptor(CloudflareInterceptor(cookies, solver))
            .addInterceptor(ProtectedSite(cookies))
            .build()
        val request = Page.newBuilder().header("Referer", "https://novels.example/").build()

        val code = client.newCall(request).execute().use { it.code }

        assertEquals(200, code)
        assertEquals(mapOf("Referer" to "https://novels.example/", "User-Agent" to "Site agent"),
            solver.headersAtSolve)
    }

    @Test
    fun theVerboseLogTellsEachSolveAndHowItEnded() {
        val lines = mutableListOf<String>()
        val logged = { solver: FakeSolver ->
            OkHttpClient.Builder().addInterceptor(CloudflareInterceptor(cookies, solver, lines::add))
                .addInterceptor(ProtectedSite(cookies)).build()
        }

        logged(FakeSolver(cookies)).fetch()
        cookies.removeAll()
        logged(FakeSolver(cookies, IllegalStateException("renderer"))).fetch()

        assertEquals(listOf("Cloudflare challenge on novels.example: solving it in the hidden WebView",
            "Cloudflare challenge on novels.example: solved",
            "Cloudflare challenge on novels.example: solving it in the hidden WebView",
            "Cloudflare challenge on novels.example: not solved, java.lang.IllegalStateException: renderer"), lines)
    }

    @Test
    fun aClearanceIsOneOtherThanTheCookieTheChallengeWasMetWith() {
        val url: HttpUrl = Page.url

        assertFalse(cookies.isCleared(url, null))

        cookies.saveFromResponse(url, listOfNotNull(Cookie.parse(url, "cf_clearance=old")))

        assertFalse(cookies.isCleared(url, "old"))
        assertTrue(cookies.isCleared(url, null))
    }
}
