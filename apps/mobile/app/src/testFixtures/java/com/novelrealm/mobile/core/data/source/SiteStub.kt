package com.novelrealm.mobile.core.data.source

import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

private const val NOT_FOUND = 404

/** What [SiteStub] answers to one request: a body, its code and its headers. */
data class SiteAnswer(val body: String, val code: Int = 200, val headers: Map<String, String> = emptyMap())

/**
 * A site in place of the network: [answer] gives the answer to each request, a 404 when it gives none, and may throw
 * an [IOException] to play a network failure. It keeps every request, so that a test reads what a source sends.
 */
class SiteStub(private val answer: (Request) -> SiteAnswer?) : Interceptor {

    private val received = CopyOnWriteArrayList<Request>()

    val requests: List<Request> get() = received.toList()

    /** The path and the query of each request, in order. */
    val paths: List<String>
        get() = received.map { it.url.encodedPath + it.url.encodedQuery?.let { query -> "?$query" }.orEmpty() }

    val client: OkHttpClient by lazy { OkHttpClient.Builder().addInterceptor(this).build() }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        received += request

        val reply = answer(request) ?: SiteAnswer("", NOT_FOUND)

        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(reply.code)
            .message("stub")
            .apply { reply.headers.forEach { (name, value) -> header(name, value) } }
            .body(reply.body.toResponseBody())
            .build()
    }
}

/** A recorded answer of a site, from the test resources under `extensions/`. */
fun recorded(path: String): String =
    checkNotNull(SiteStub::class.java.getResource("/extensions/$path")) { "No recorded answer $path" }.readText()
