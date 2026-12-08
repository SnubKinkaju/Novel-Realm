package com.novelrealm.mobile.core.network

import java.io.IOException
import okhttp3.CacheControl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * A GET that the network cannot carry is answered from the HTTP cache, however old the answer kept there: the API lets
 * its clients keep the chapters and the page of a novel, so a title and the chapters read online open offline too.
 * With nothing usable in the cache, the failure of the network is thrown as it came.
 *
 * The API marks these answers `max-age=0` rather than `no-cache`: both are revalidated at each use online, but OkHttp
 * never serves a `no-cache` answer without the network, even to a request that accepts a stale one.
 */
class CacheFallbackInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        return try {
            chain.proceed(request)
        } catch (failure: IOException) {
            val kept = if (request.method == "GET" && !chain.call().isCanceled()) kept(chain, request) else null

            kept ?: throw failure
        }
    }

    private fun kept(chain: Interceptor.Chain, request: Request): Response? {
        val cached = try {
            chain.proceed(request.newBuilder().cacheControl(CacheControl.FORCE_CACHE).build())
        } catch (_: IOException) {
            null
        }

        if (cached != null && cached.cacheResponse == null) cached.close()

        return cached?.takeIf { it.cacheResponse != null }
    }
}
