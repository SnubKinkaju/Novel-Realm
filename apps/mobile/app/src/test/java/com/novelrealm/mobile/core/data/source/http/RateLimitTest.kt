package com.novelrealm.mobile.core.data.source.http

import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val SECOND_NANOS = 1.seconds.inWholeNanoseconds

class RateLimitTest {

    private val call = OkHttpClient().newCall(Request.Builder().url("https://example.org/").build())

    @Test
    fun theWindowLetsItsPermitsThroughThenWaitsForTheOldestToLeaveIt() {
        val window = RateWindow(permits = 2, period = 1.seconds, interval = 0.seconds) { 0L }

        window.acquire(call)
        window.acquire(call)

        assertEquals(SECOND_NANOS, window.waitBefore(0))
        assertEquals(SECOND_NANOS / 4, window.waitBefore(SECOND_NANOS * 3 / 4))
        assertEquals(0L, window.waitBefore(SECOND_NANOS))
    }

    @Test
    fun theIntervalSpacesTwoRequestsEvenWithPermitsLeft() {
        val window = RateWindow(permits = 10, period = 1.seconds, interval = 500.milliseconds) { 0L }

        window.acquire(call)

        assertEquals(400.milliseconds.inWholeNanoseconds, window.waitBefore(100.milliseconds.inWholeNanoseconds))
    }

    @Test
    fun theRulesOfAClientShareOneRateLimiterAfterTheOtherInterceptors() {
        val client = OkHttpClient.Builder()
            .rateLimit(1) { it.host == "api.example.org" }
            .rateLimit(5)
            .build()

        assertEquals(1, client.networkInterceptors.count { it is RateLimitInterceptor })
        assertEquals(1, client.interceptors.count { it === RateLimitInterceptor.Tagging })
    }

    @Test
    fun anAddressWaitsOnTheFirstRuleThatAcceptsItAndNoneWhenNoRuleDoes() {
        val client = OkHttpClient.Builder()
            .rateLimit(1, period = 3.seconds) { it.encodedPath == "/search" }
            .rateLimit(5) { it.host == "example.org" }
            .build()
        val limiter = client.networkInterceptors.filterIsInstance<RateLimitInterceptor>().single()

        assertEquals(3.seconds, limiter.ruleFor("https://example.org/search?q=x".toHttpUrl())?.window?.period)
        assertEquals(5, limiter.ruleFor("https://example.org/books".toHttpUrl())?.window?.permits)
        assertNull(limiter.ruleFor("https://images.example.org/cover.jpg".toHttpUrl()))
    }

    @Test
    fun theRequestsToASiteLeaveAtThePaceItsSourceDeclared() {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)

        server.createContext("/") { exchange ->
            exchange.sendResponseHeaders(200, -1)
            exchange.close()
        }

        server.start()

        try {
            val client = OkHttpClient.Builder().rateLimit(1, period = 300.milliseconds).build()
            val url = "http://127.0.0.1:${server.address.port}/"
            val started = System.nanoTime()

            repeat(3) { client.newCall(Request.Builder().url(url).build()).execute().close() }

            assertTrue(System.nanoTime() - started >= 600.milliseconds.inWholeNanoseconds)
        } finally {
            server.stop(0)
        }
    }
}
