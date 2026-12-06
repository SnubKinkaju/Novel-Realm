// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.network

import java.io.IOException
import okhttp3.Interceptor
import okhttp3.Response

/**
 * The first interceptor of the client: any exception thrown further down the chain leaves as an [IOException]. OkHttp
 * hands an [IOException] to the caller, which turns it into an [ApiResult.Error], but rethrows any other exception on
 * its dispatcher thread, where nothing catches it and the process dies: a Keystore failure while the token is read, or
 * a session callback that throws. An [Error] such as an out-of-memory still leaves as it came.
 */
class UncaughtExceptionInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response =
        runCatching { chain.proceed(chain.request()) }.getOrElse { failure ->
            throw if (failure is IOException || failure !is Exception) failure else IOException(failure)
        }
}
