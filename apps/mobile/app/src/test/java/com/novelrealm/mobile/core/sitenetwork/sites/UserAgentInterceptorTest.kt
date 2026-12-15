package com.novelrealm.mobile.core.sitenetwork.sites

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

private val Page = Request.Builder().url("https://novels.example/").build()

class UserAgentInterceptorTest {

    private fun sentUserAgent(request: Request): String? {
        var sent: String? = null
        val client = OkHttpClient.Builder()
            .addInterceptor(UserAgentInterceptor { "Default agent" })
            .addInterceptor(Interceptor { chain ->
                sent = chain.request().header("User-Agent")
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body("".toResponseBody()).build()
            })
            .build()

        client.newCall(request).execute().close()

        return sent
    }

    @Test
    fun aRequestWithoutAUserAgentGetsTheDefaultOne() {
        assertEquals("Default agent", sentUserAgent(Page))
    }

    @Test
    fun aSourceKeepsTheUserAgentItSets() {
        assertEquals("Source agent", sentUserAgent(Page.newBuilder().header("User-Agent", "Source agent").build()))
    }
}
