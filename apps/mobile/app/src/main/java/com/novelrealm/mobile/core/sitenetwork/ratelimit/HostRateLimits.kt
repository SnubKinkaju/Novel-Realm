package com.novelrealm.mobile.core.sitenetwork.ratelimit

import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import okhttp3.HttpUrl

/**
 * At most [permits] requests start in any [period], those to a path that starts with one of [sparedPaths] aside, as
 * keiyoushi's `rateLimit` spares the images of `/wp-content/uploads/`.
 */
data class RateLimit(val permits: Int, val period: Duration = 1.seconds, val sparedPaths: List<String> = emptyList()) {
    init {
        require(permits > 0 && period.isPositive()) { "A rate limit lets at least one request through a period" }
    }

    /** Whether a request to [url] counts in this budget. */
    fun counts(url: HttpUrl): Boolean = sparedPaths.none { url.encodedPath.startsWith(it) }
}

/**
 * The budgets of each host of the sites, one set for the whole app: Mihon gives each client of a source a limiter of
 * its own, so that browsing, a search, the library update and the downloads of one site each spent a budget of their
 * own, and two sources of one site two. Here every client of the sites asks the same window of a host, which holds
 * every budget declared for it, and a host that answers 429 pauses them all.
 */
class HostRateLimits internal constructor(private val clock: () -> Long) {

    constructor() : this(SystemClock::elapsedRealtime)

    private val windows = ConcurrentHashMap<String, HostWindow>()

    /** Gives [host] a budget a source declares for it, which holds beside every other budget declared for the host. */
    fun limit(host: String, budget: RateLimit) = window(host).limit(budget)

    internal fun window(host: String): HostWindow = windows.computeIfAbsent(host) { HostWindow(clock) }
}
