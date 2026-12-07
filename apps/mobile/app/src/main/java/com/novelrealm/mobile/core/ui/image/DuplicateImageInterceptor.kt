// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.ui.image

import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.SuccessResult

/**
 * One fetch for the same image shown several times at once, as an author's avatar beside each of their comments: the
 * requests that start together would each miss both caches, so the later ones wait for the first, then read its
 * bitmap from the memory cache, or its file from the disk cache when they need it larger. Mihon keys on the size too,
 * and leaves the fetch to its cover fetcher; Coil 3's network fetcher leaves concurrent requests uncoordinated by
 * default, hence the URL alone here.
 */
class DuplicateImageInterceptor : Interceptor {
    private val requests = ConcurrentRequests<ImageResult> { it is SuccessResult }

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val key = request.data to request.memoryCacheKey

        return requests.run(key) { chain.proceed() }
    }
}
