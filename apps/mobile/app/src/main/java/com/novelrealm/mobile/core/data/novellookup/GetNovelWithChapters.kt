// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/manga/interactor/
// GetMangaWithChapters.kt.
// Modified for Novel Realm: manga renamed novel; no scanlator filter; the chapters the site still lists, each with how
// far it was read.
package com.novelrealm.mobile.core.data.novellookup

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novel.NovelRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class GetNovelWithChapters(
    private val novelRepository: NovelRepository,
    private val chapterRepository: ChapterRepository,
) {

    fun subscribe(id: Long): Flow<Pair<Novel, List<Chapter>>> =
        combine(novelRepository.subscribeNovel(id), chapterRepository.subscribeChaptersByNovelId(id), ::Pair)

    suspend fun awaitNovel(id: Long): Novel = novelRepository.getNovelById(id)
}
