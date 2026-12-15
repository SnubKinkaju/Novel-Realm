package com.novelrealm.mobile.core.data.source.behaviour

import com.novelrealm.mobile.core.data.source.http.rateLimit
import com.novelrealm.mobile.core.sitenetwork.ratelimit.RateLimit
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration
import kotlinx.serialization.Serializable
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/**
 * What a site asks of the client that reads it, `network` in a theme or site file: its rate limits, the headers it
 * expects on every request and its timeouts. keiyoushi writes them in `configureClient` and `configureHeaders`.
 */
@Serializable
data class NetworkRules(
    val rateLimit: List<SiteRateLimit> = emptyList(),
    val headers: Map<String, String> = emptyMap(),
    val timeouts: SiteTimeouts? = null,
)

/**
 * At most [permits] requests every [periodSeconds], [intervalMillis] apart, as keiyoushi's `rateLimit`; only to the
 * host of the site when [hostOnly], and never for a path that starts with one of [exceptPathPrefix], such as the
 * images of `/wp-content/uploads/`. The first rule that takes an address applies.
 */
@Serializable
data class SiteRateLimit(
    val permits: Int,
    val periodSeconds: Double = 1.0,
    val intervalMillis: Long = 0,
    val hostOnly: Boolean = false,
    val exceptPathPrefix: List<String> = emptyList(),
)

@Serializable
data class SiteTimeouts(val connectSeconds: Long? = null, val readSeconds: Long? = null)

/** Adds the rate limits and timeouts of [rules] for the site at [baseUrl]. */
fun OkHttpClient.Builder.applyNetworkRules(rules: NetworkRules, baseUrl: String): OkHttpClient.Builder = apply {
    val host = baseUrl.toHttpUrl().host

    rules.rateLimit.forEach { limit ->
        rateLimit(limit.permits, limit.periodSeconds.seconds, limit.intervalMillis.milliseconds) { url ->
            (!limit.hostOnly || url.host == host) && limit.exceptPathPrefix.none { url.encodedPath.startsWith(it) }
        }
    }

    rules.timeouts?.connectSeconds?.let { connectTimeout(it.seconds.toJavaDuration()) }
    rules.timeouts?.readSeconds?.let { readTimeout(it.seconds.toJavaDuration()) }
}

/**
 * The budgets the rate limits of [rules] give the hosts of the site, in the registry every client of the sites shares:
 * the permits of a period, and one request per interval when the rule spaces them, both sparing the paths the rule
 * spares, such as the images.
 */
fun NetworkRules.hostBudgets(): List<RateLimit> = rateLimit.flatMap { limit ->
    listOfNotNull(RateLimit(limit.permits, limit.periodSeconds.seconds, limit.exceptPathPrefix),
        limit.intervalMillis.takeIf { it > 0 }?.let { RateLimit(1, it.milliseconds, limit.exceptPathPrefix) })
}

/** Sets the headers of [rules] on every request of the site. */
fun Headers.Builder.applyNetworkRules(rules: NetworkRules): Headers.Builder = apply {
    rules.headers.forEach { (name, value) -> set(name, value) }
}
