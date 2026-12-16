// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/data/coil/MangaCoverKeyer.kt.
// Modified for Novel Realm: manga renamed novel; one keyer for a Novel or a NovelCover; a custom cover is keyed by the
// sha256 of its image, which the row holds, so the key reads no file.
package com.novelrealm.mobile.core.data.cover

import coil3.key.Keyer
import coil3.request.Options
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novel.NovelCover
import com.novelrealm.mobile.core.data.novel.asNovelCover

/** The key of a novel's cover in the image loader's caches: its custom cover, or its address, and when it changed. */
class NovelCoverKeyer<T : Any>(private val cover: (T) -> NovelCover) : Keyer<T> {

    override fun key(data: T, options: Options): String = coverKey(cover(data))

    companion object {
        fun forNovel() = NovelCoverKeyer<Novel> { it.asNovelCover() }

        fun forNovelCover() = NovelCoverKeyer<NovelCover> { it }
    }
}

internal fun coverKey(cover: NovelCover): String = if (cover.isNovelFavorite && cover.customCover != null) {
    "${cover.customCover};${cover.lastModified}"
} else {
    "${cover.url};${cover.lastModified}"
}
