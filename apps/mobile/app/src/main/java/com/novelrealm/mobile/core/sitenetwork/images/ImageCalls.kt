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
 * app/src/main/java/eu/kanade/tachiyomi/data/coil/MangaCoverFetcher.kt (executeNetworkRequest, newRequest)
 * Modified for Novel Realm.
 */
package com.novelrealm.mobile.core.sitenetwork.images

import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request

private const val REFERER = "Referer"

// Coil keeps the images on a disk cache of its own: they would only push the pages of the sites out of theirs.
private val NO_STORE = CacheControl.Builder().noStore().build()

/**
 * What a source reads its site with: its client, the headers it sends, and the address it reads an image of its site
 * from, which differs when the host of the images of the site moved.
 */
class SourceClient(val client: Call.Factory, val headers: Headers, val imageUrl: (HttpUrl) -> HttpUrl = { it })

/**
 * The calls of the images, as Mihon's cover fetcher makes them: an image of a site leaves through the client of its
 * source with the headers of that source, so with its cookies, its user agent, Cloudflare and the budgets of its host.
 * Its source is the one whose site [sourceAt] finds at its host, or else at the host of its `Referer`, since a cover
 * served from another host is asked with the headers of its source, and an image kept at a host its site left is asked
 * at the host that took it over. An image of the API leaves through [api], which shares the connections of the API,
 * and any other through [sites], the client of the sites, as Mihon's image loader sends every image that is not a
 * cover.
 */
class ImageCalls(
    private val apiHost: String,
    private val api: Call.Factory,
    private val sites: Call.Factory,
    private val sourceAt: (host: String) -> SourceClient?,
) : Call.Factory {

    override fun newCall(request: Request): Call {
        if (request.url.host == apiHost) return api.newCall(request)

        val source = sourceAt(request.url.host) ?: request.header(REFERER)?.toHttpUrlOrNull()?.host?.let(sourceAt)
        val sent = request.newBuilder().url(source?.imageUrl(request.url) ?: request.url).cacheControl(NO_STORE)

        source?.headers?.forEach { (name, value) -> if (request.header(name) == null) sent.header(name, value) }

        return (source?.client ?: sites).newCall(sent.build())
    }
}
