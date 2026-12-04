package com.novelrealm.mobile.testing

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer

private const val OK = 200
private const val JSON_MEDIA_TYPE = "application/json"

/**
 * Answers every request with [json] in place of the network, and keeps the last request, so that a repository test
 * reads what the generated client sends on the wire.
 */
class ServerStub(private val json: String) : Interceptor {

    private var received: Request? = null

    /** The method, the path and the query string of the last request. */
    fun line(): String {
        val url = received?.url
        val query = url?.encodedQuery?.let { "?$it" }.orEmpty()

        return "${received?.method} ${url?.encodedPath}$query"
    }

    /** The body of the last request, empty when it had none. */
    fun body(): String = Buffer().also { buffer -> received?.body?.writeTo(buffer) }.readUtf8()

    override fun intercept(chain: Interceptor.Chain): Response {
        received = chain.request()

        return Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(OK)
            .message("stub")
            .body(json.toResponseBody(JSON_MEDIA_TYPE.toMediaType()))
            .build()
    }
}
