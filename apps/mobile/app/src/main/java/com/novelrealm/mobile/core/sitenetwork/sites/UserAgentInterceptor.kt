/*
 * Copyright 2015 Javier Tomás
 * Copyright 2024 Mihon Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Ported from Mihon (https://github.com/mihonapp/mihon) at commit 6770b88:
 * core/common/src/main/kotlin/eu/kanade/tachiyomi/network/interceptor/UserAgentInterceptor.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.sitenetwork.sites

import okhttp3.Interceptor
import okhttp3.Response

private const val USER_AGENT = "User-Agent"

/** Gives the default user agent to a request that carries none: a source that sets its own keeps it. */
class UserAgentInterceptor(private val userAgent: () -> String) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        if (!request.header(USER_AGENT).isNullOrEmpty()) return chain.proceed(request)

        return chain.proceed(request.newBuilder().header(USER_AGENT, userAgent()).build())
    }
}
