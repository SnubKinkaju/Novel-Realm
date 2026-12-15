// Copyright 2015 Javier Tomás
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from keiyoushi/extensions-source at f8ef75b4, core/src/main/kotlin/keiyoushi/source/model/SMangaUpdate.kt and
// core/src/main/kotlin/keiyoushi/source/internal/Once.kt.
// Modified for Novel Realm: a novel in place of a manga, each callback run once by the update itself.
package com.novelrealm.mobile.core.data.source.novel

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * What a source found for a novel: its details and its chapters, each fetched on its first call only, so that a
 * caller asks for no more than it needs and a second call costs nothing.
 */
class SNovelUpdate(novel: suspend () -> SNovel, chapters: suspend () -> List<SChapter>) {

    constructor(novel: SNovel, chapters: List<SChapter>) : this({ novel }, { chapters })

    constructor(novel: SNovel, chapters: suspend () -> List<SChapter>) : this({ novel }, chapters)

    val novel: suspend () -> SNovel = Once(novel)::get

    val chapters: suspend () -> List<SChapter> = Once(chapters)::get
}

/** Runs [block] until it succeeds once: the later calls, and those waiting meanwhile, get that result. */
private class Once<T : Any>(private val block: suspend () -> T) {

    private val lock = Mutex()
    private var result: T? = null

    suspend fun get(): T = lock.withLock { result ?: block().also { result = it } }
}
