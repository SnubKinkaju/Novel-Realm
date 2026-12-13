package com.novelrealm.mobile.core.network

import java.util.Locale
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Tells the API the language the app shows, so that what the server words, such as its error messages, comes in the
 * same language. The default locale follows the app's language, the member's choice or the system's.
 */
class LanguageInterceptor(private val language: () -> Locale = Locale::getDefault) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response =
        chain.proceed(chain.request().newBuilder().header("Accept-Language", language().toLanguageTag()).build())
}
