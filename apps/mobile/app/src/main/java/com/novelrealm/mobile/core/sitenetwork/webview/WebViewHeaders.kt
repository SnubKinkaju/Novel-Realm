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
 * core/common/src/main/kotlin/eu/kanade/tachiyomi/util/system/WebViewUtil.kt
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.sitenetwork.webview

import java.util.Locale
import okhttp3.Headers

/** Chromium refuses these with `net::ERR_INVALID_ARGUMENT`, and kills the renderer for an `Origin` it did not set. */
private val UNSAFE_HEADER_NAMES = setOf(
    "content-length", "host", "trailer", "te", "upgrade", "cookie2", "keep-alive", "transfer-encoding", "set-cookie",
    "origin",
)

private const val PROXY_HEADER_PREFIX = "proxy-"

/** The headers a WebView may load a page with: the unsafe ones dropped, the first value kept for each name. */
fun Headers.toWebViewHeaders(): Map<String, String> =
    filter { (name, value) -> isRequestHeaderSafe(name, value) }
        .groupBy(keySelector = { (name, _) -> name }) { (_, value) -> value }
        .mapValues { (_, values) -> values.first() }

// Based on IsRequestHeaderSafe in
// https://source.chromium.org/chromium/chromium/src/+/main:services/network/public/cpp/header_util.cc
private fun isRequestHeaderSafe(name: String, value: String): Boolean {
    val lowerName = name.lowercase(Locale.ENGLISH)
    val upgrades = lowerName == "connection" && value.lowercase(Locale.ENGLISH) == "upgrade"

    return lowerName !in UNSAFE_HEADER_NAMES && !lowerName.startsWith(PROXY_HEADER_PREFIX) && !upgrades
}
