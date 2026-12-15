package com.novelrealm.mobile.core.data.source.behaviour

import com.novelrealm.mobile.core.data.source.http.RateLimitInterceptor
import com.novelrealm.mobile.core.sitenetwork.ratelimit.RateLimit
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import okhttp3.Headers
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkRulesTest {

    @Test
    fun theHeadersOfTheSiteAreSetOnEveryRequest() {
        val rules = NetworkRules(headers = mapOf("Accept-Language" to "fr-FR", "Referer" to "https://site.test/home"))

        val headers = Headers.Builder().set("Referer", "https://site.test/").applyNetworkRules(rules).build()

        assertEquals("fr-FR", headers["Accept-Language"])
        assertEquals("https://site.test/home", headers["Referer"])
    }

    @Test
    fun theRateLimitsAreTheRulesOfOneNetworkInterceptor() {
        val limits = listOf(SiteRateLimit(permits = 2), SiteRateLimit(permits = 1, hostOnly = true))
        val rules = NetworkRules(rateLimit = limits)

        val client = OkHttpClient.Builder().applyNetworkRules(rules, "https://site.test").build()

        assertEquals(1, client.networkInterceptors.count { it is RateLimitInterceptor })
    }

    @Test
    fun theLimitsOfTheSiteBecomeTheBudgetsOfItsHostsSparingThePathsTheySpare() {
        val images = listOf("/images")
        val limits = listOf(SiteRateLimit(permits = 2, periodSeconds = 0.5, intervalMillis = 300),
            SiteRateLimit(permits = 9, intervalMillis = 100, exceptPathPrefix = images), SiteRateLimit(permits = 4))
        val budgets = listOf(RateLimit(2, 500.milliseconds), RateLimit(1, 300.milliseconds),
            RateLimit(9, 1.seconds, images), RateLimit(1, 100.milliseconds, images), RateLimit(4, 1.seconds))

        assertEquals(budgets, NetworkRules(rateLimit = limits).hostBudgets())
    }

    @Test
    fun theTimeoutsReplaceThoseOfTheClient() {
        val rules = NetworkRules(timeouts = SiteTimeouts(connectSeconds = 7, readSeconds = 40))

        val client = OkHttpClient.Builder().applyNetworkRules(rules, "https://site.test").build()

        assertEquals(7_000, client.connectTimeoutMillis)
        assertEquals(40_000, client.readTimeoutMillis)
    }

    @Test
    fun noRuleLeavesTheClientAsItWas() {
        val client = OkHttpClient.Builder().applyNetworkRules(NetworkRules(), "https://site.test").build()

        assertTrue(client.networkInterceptors.isEmpty())
        assertEquals(OkHttpClient().readTimeoutMillis, client.readTimeoutMillis)
    }
}
