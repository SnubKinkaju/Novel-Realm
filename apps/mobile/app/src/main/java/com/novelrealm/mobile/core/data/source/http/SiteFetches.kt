package com.novelrealm.mobile.core.data.source.http

import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.HttpUrl

/**
 * The addresses the calls of one coroutine asked a site for, which every call of this package records: a listing
 * that failed or found nothing takes its answers back out of the cache, so that a retry asks the site again rather
 * than reading the same answer for the ten minutes a page stays fresh.
 */
class SiteFetches : AbstractCoroutineContextElement(SiteFetches) {

    private val urls = ConcurrentHashMap.newKeySet<String>()

    fun record(url: HttpUrl) {
        urls.add(url.toString())
    }

    /** Removes from [cache] every answer of the addresses recorded. */
    fun forget(cache: Cache?) {
        val entries = cache?.urls() ?: return

        while (entries.hasNext()) {
            if (entries.next() in urls) entries.remove()
        }
    }

    companion object Key : CoroutineContext.Key<SiteFetches>
}

/**
 * Runs [block], and when it fails, or [kept] refuses what it found, leaves none of the answers of its calls in
 * [cache]: an empty or failed answer of a site is never kept as a success.
 */
suspend fun <T> uncachedUnlessKept(cache: Cache?, kept: (T) -> Boolean, block: suspend () -> T): T {
    val fetches = SiteFetches()
    val result = runCatching { withContext(fetches) { block() } }
    val failure = result.exceptionOrNull()

    if (failure is CancellationException) throw failure

    if (failure != null || !kept(result.getOrThrow())) fetches.forget(cache)

    return result.getOrThrow()
}
