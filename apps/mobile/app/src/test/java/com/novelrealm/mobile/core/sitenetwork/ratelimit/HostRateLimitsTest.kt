package com.novelrealm.mobile.core.sitenetwork.ratelimit

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HostRateLimitsTest {

    @Test
    fun everyClientOfASiteSharesTheWindowOfItsHost() {
        val limits = HostRateLimits { 0L }

        assertSame(limits.window("novels.example"), limits.window("novels.example"))
        assertNotSame(limits.window("novels.example"), limits.window("other.example"))
    }

    @Test
    fun aBudgetIsGivenToItsHostAlone() {
        val limits = HostRateLimits { 0L }
        val client = OkHttpClient()
        val page = { host: String -> client.newCall(Request.Builder().url("https://$host/").build()) }

        limits.limit("novels.example", RateLimit(1, 1.seconds))
        limits.window("novels.example").acquire(page("novels.example"))

        assertEquals(0L, limits.window("other.example").acquire(page("other.example")))
        assertEquals(0L, limits.window("other.example").acquire(page("other.example")))
    }

    @Test
    fun aBudgetCountsEveryPathButThoseItSpares() {
        val budget = RateLimit(1, 500.milliseconds, sparedPaths = listOf("/wp-content/uploads/", "/covers/"))

        assertTrue(budget.counts("https://novels.example/novel/a-river/".toHttpUrl()))
        assertTrue(budget.counts("https://novels.example/wp-content/themes/a.css".toHttpUrl()))
        assertFalse(budget.counts("https://novels.example/wp-content/uploads/2024/cover.jpg".toHttpUrl()))
        assertFalse(budget.counts("https://cdn.novels.example/covers/1.webp".toHttpUrl()))
        assertTrue(RateLimit(1, 1.seconds).counts("https://novels.example/covers/1.webp".toHttpUrl()))
    }

    @Test
    fun aBudgetLetsAtLeastOneRequestThrough() {
        assertTrue(runCatching { RateLimit(0) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { RateLimit(1, 0.seconds) }.exceptionOrNull() is IllegalArgumentException)
    }
}
