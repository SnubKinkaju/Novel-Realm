package com.novelrealm.mobile.core.network

import java.util.Locale
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

private val Novel = Request.Builder().url("http://127.0.0.1:9/api/novels/1").build()

class LanguageInterceptorTest {

    private fun sentLanguage(locale: Locale): String? {
        var sent: String? = null
        val client = OkHttpClient.Builder()
            .addInterceptor(LanguageInterceptor { locale })
            .addInterceptor(Interceptor { chain ->
                sent = chain.request().header("Accept-Language")
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                    .body("".toResponseBody()).build()
            })
            .build()

        client.newCall(Novel).execute().close()

        return sent
    }

    @Test
    fun eachRequestCarriesTheLanguageTheAppShows() {
        assertEquals("fr", sentLanguage(Locale.FRENCH))
        assertEquals("en-GB", sentLanguage(Locale.UK))
    }
}
