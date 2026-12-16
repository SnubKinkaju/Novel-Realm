// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, source-api/src/main/kotlin/eu/kanade/tachiyomi/source/online/HttpSource.kt.
// Modified for Novel Realm: the HTTP client of the sites passed to the constructor rather than injected, novels in
// place of manga, the deprecated request and parse helpers moved to ParsedHttpSource, their only user, and the id
// derived from the key of the site alone.
package com.novelrealm.mobile.core.data.source.online

import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import java.security.MessageDigest
import okhttp3.Headers
import okhttp3.OkHttpClient

private const val ID_BYTES = 8
private const val BITS_PER_BYTE = 8
private const val BYTE_MASK = 0xffL

/**
 * A source that reads a website through [network], the HTTP client of the sites: it never carries the session of the
 * Novel Realm API.
 */
abstract class HttpSource(protected val network: OkHttpClient) : CatalogueSource {

    /** The address of the site without the trailing slash, such as `https://example.org`. */
    abstract val baseUrl: String

    /**
     * The key of the site in the index, unique and never changed. The id derives from it alone, so that a new display
     * name or a new [versionId] keeps the novels the member stored under the source.
     */
    open val key: String get() = name.lowercase()

    /** Mihon's version of the source, which no longer changes the id: a site whose addresses changed is migrated. */
    open val versionId: Int = 1

    override val id: Long by lazy { generateId(key) }

    val headers: Headers by lazy { headersBuilder().build() }

    open val client: OkHttpClient get() = network

    /** The page "Open in WebView" opens from the browse screen. */
    open fun getHomeUrl(): String = baseUrl

    protected open fun headersBuilder(): Headers.Builder = Headers.Builder()

    override fun toString(): String = "$name (${lang.uppercase()})"

    /** The address of [novel] on the site, which the WebView opens and a share sends. */
    open fun getNovelUrl(novel: SNovel): String = baseUrl + novel.url

    /** The address of [chapter] on the site, which the WebView opens and a share sends. */
    open fun getChapterUrl(chapter: SChapter): String = baseUrl + chapter.url

    companion object {
        /** The id of the source of the site [key]: the first 64 bits of its MD5, sign bit cleared, as Mihon has it. */
        fun generateId(key: String): Long {
            val bytes = MessageDigest.getInstance("MD5").digest(key.toByteArray())

            return (0 until ID_BYTES)
                .map { bytes[it].toLong() and BYTE_MASK shl BITS_PER_BYTE * (ID_BYTES - 1 - it) }
                .reduce(Long::or) and Long.MAX_VALUE
        }
    }
}
