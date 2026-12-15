// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, core/common/src/main/kotlin/eu/kanade/tachiyomi/network/Requests.kt.
// Modified for Novel Realm: GET and POST named getRequest and postRequest, as the project names its functions, and
// without PUT and DELETE, which no source sends.
package com.novelrealm.mobile.core.data.source.http

import okhttp3.CacheControl
import okhttp3.FormBody
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.RequestBody

private val EMPTY_HEADERS = Headers.Builder().build()
private val EMPTY_FORM: RequestBody = FormBody.Builder().build()

fun getRequest(
    url: HttpUrl,
    headers: Headers = EMPTY_HEADERS,
    cache: CacheControl = DEFAULT_CACHE_CONTROL,
): Request = Request.Builder().url(url).headers(headers).cacheControl(cache).build()

fun getRequest(
    url: String,
    headers: Headers = EMPTY_HEADERS,
    cache: CacheControl = DEFAULT_CACHE_CONTROL,
): Request = getRequest(url.toHttpUrl(), headers, cache)

fun postRequest(
    url: HttpUrl,
    headers: Headers = EMPTY_HEADERS,
    body: RequestBody = EMPTY_FORM,
    cache: CacheControl = DEFAULT_CACHE_CONTROL,
): Request = Request.Builder().url(url).post(body).headers(headers).cacheControl(cache).build()
