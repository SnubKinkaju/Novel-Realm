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
 * app/src/main/java/eu/kanade/tachiyomi/data/coil/MangaCoverFetcher.kt (httpLoader, writeResponseToCoverCache,
 * fileLoader), app/src/main/java/eu/kanade/tachiyomi/data/coil/MangaCoverKeyer.kt and
 * app/src/main/java/eu/kanade/tachiyomi/data/cache/CoverCache.kt
 * Modified for Novel Realm: the covers of the library are a disk cache of their own rather than a folder of files,
 * since the server keeps the library and the app learns of no removal; the network and the cache of the other images
 * are those of Coil's fetcher of addresses, which this one asks for a cover it does not keep yet.
 */
package com.novelrealm.mobile.core.ui.image

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import coil3.toUri

/**
 * A cover of the library, which [LibraryCoverFetcher] keeps apart from the covers of the browses, as Mihon's library
 * covers live in its CoverCache: a long browse of the sites never pushes them out.
 */
data class LibraryCoverImage(val url: String)

/** The key of a cover of the library is its address, as for any other image, so every cache of it stays shared. */
class LibraryCoverKeyer : Keyer<LibraryCoverImage> {
    override fun key(data: LibraryCoverImage, options: Options): String = data.url
}

/**
 * Reads a cover of the library from [covers], else fetches it as any image of its address, from Coil's disk cache or
 * the network, and keeps it in [covers] before it is decoded.
 */
class LibraryCoverFetcher(
    private val url: String,
    private val options: Options,
    private val imageLoader: ImageLoader,
    private val covers: DiskCache,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val kept = if (options.diskCachePolicy.readEnabled) covers.openSnapshot(url) else null

        if (kept != null) return kept.result(DataSource.DISK)

        val fetched = imageLoader.components.newFetcher(url.toUri(), options, imageLoader)?.first?.fetch()

        return if (fetched is SourceFetchResult && options.diskCachePolicy.writeEnabled) keep(fetched) ?: fetched
            else fetched
    }

    /** Writes [fetched] to [covers] and reads it from there; null when another request is writing the same cover. */
    private fun keep(fetched: SourceFetchResult): FetchResult? {
        val editor = covers.openEditor(url) ?: return null
        var written = false

        try {
            fetched.source.use { source -> covers.fileSystem.write(editor.data) { writeAll(source.source()) } }
            written = true

            return checkNotNull(editor.commitAndOpenSnapshot()) { "The cover of $url was kept but cannot be read" }
                .result(fetched.dataSource)
        } finally {
            if (!written) editor.abort()
        }
    }

    private fun DiskCache.Snapshot.result(dataSource: DataSource) = SourceFetchResult(
        ImageSource(data, covers.fileSystem, diskCacheKey = url, closeable = this), mimeType = null, dataSource)

    /** Opens [covers] on the first cover of the library, away from the main thread, as Mihon's cover cache. */
    class Factory(private val covers: Lazy<DiskCache>) : Fetcher.Factory<LibraryCoverImage> {
        override fun create(data: LibraryCoverImage, options: Options, imageLoader: ImageLoader): Fetcher =
            LibraryCoverFetcher(data.url, options, imageLoader, covers.value)
    }
}
