// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/coil/ExtensionIconFetcher.kt.
// Modified for Novel Realm: the logo of a site is a file of the extensions, kept by the app or bundled in its APK,
// rather than the launcher icon of an installed APK, so its bytes are handed to Coil's decoder and keyed by their
// sha256 rather than by a package and its version.
package com.novelrealm.mobile.core.data.source.siteicon

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import com.novelrealm.mobile.core.data.source.index.ExtensionIcon
import java.io.IOException
import okio.Buffer

/**
 * The logo of a site, read by [read] from the files of the extensions at hand, never from the network. Coil's disk
 * cache is left out, as for Mihon's icons: the bytes are on the disk already, and the bitmap stays in the memory cache.
 */
class SiteIconFetcher(
    private val icon: ExtensionIcon,
    private val read: (ExtensionIcon) -> ByteArray?,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val bytes = read(icon) ?: throw IOException("No logo at hand for ${icon.path}")

        return SourceFetchResult(
            source = ImageSource(Buffer().write(bytes), options.fileSystem),
            mimeType = null,
            dataSource = DataSource.DISK,
        )
    }

    class Factory(private val read: (ExtensionIcon) -> ByteArray?) : Fetcher.Factory<ExtensionIcon> {
        override fun create(data: ExtensionIcon, options: Options, imageLoader: ImageLoader): Fetcher =
            SiteIconFetcher(data, read, options)
    }
}

/** The key of a logo in the memory cache: its sha256, so that a new logo of a site never draws the old one. */
class SiteIconKeyer : Keyer<ExtensionIcon> {
    override fun key(data: ExtensionIcon, options: Options): String = "site-icon;${data.sha256}"
}
