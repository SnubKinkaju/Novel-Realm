package com.novelrealm.mobile.core.data.syncrun

import com.novelrealm.client.api.SyncApi
import com.novelrealm.client.model.SyncRequest
import com.novelrealm.client.model.SyncResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.Response
import okio.BufferedSink
import okio.GzipSink
import okio.buffer
import retrofit2.Retrofit
import retrofit2.create

/** Sends one batch to `POST /api/sync` and returns the server's answer. */
fun interface SyncTransport {
    suspend fun send(request: SyncRequest): ApiResult<SyncResponse>

    companion object {
        /**
         * The transport over the app's Retrofit, its session and its interceptors, with the body of a batch gzipped:
         * a first push of a long library weighs megabytes as JSON, a tenth of that compressed.
         */
        fun over(retrofit: Retrofit): SyncTransport {
            val client = (retrofit.callFactory() as OkHttpClient).newBuilder().addInterceptor(GzipRequests).build()
            val api = retrofit.newBuilder().client(client).build().create<SyncApi>()

            return SyncTransport { request -> safeApiCall { api.sync(request) } }
        }
    }
}

/** Compresses the body of a request the server decompresses, as its `SyncBodyFilter` does for the sync. */
private object GzipRequests : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val body = request.body

        if (body == null || request.header(CONTENT_ENCODING) != null) return chain.proceed(request)

        return chain.proceed(
            request.newBuilder()
                .header(CONTENT_ENCODING, GZIP)
                .method(request.method, Gzipped(body))
                .build(),
        )
    }

    private class Gzipped(private val body: RequestBody) : RequestBody() {
        override fun contentType(): MediaType? = body.contentType()

        override fun contentLength(): Long = -1

        override fun writeTo(sink: BufferedSink) {
            GzipSink(sink).buffer().use(body::writeTo)
        }
    }

    private const val CONTENT_ENCODING = "Content-Encoding"
    private const val GZIP = "gzip"
}
