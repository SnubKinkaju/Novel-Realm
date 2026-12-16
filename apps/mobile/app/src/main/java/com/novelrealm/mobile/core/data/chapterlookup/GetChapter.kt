// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/chapter/interactor/GetChapter.kt.
// Modified for Novel Realm: manga renamed novel; a chapter that is not there is null without a log, the repository's
// failures propagating.
package com.novelrealm.mobile.core.data.chapterlookup

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chapter.ChapterRepository

class GetChapter(private val chapterRepository: ChapterRepository) {

    suspend fun await(id: Long): Chapter? = chapterRepository.getChapterById(id)

    suspend fun await(url: String, novelId: Long): Chapter? = chapterRepository.getChapterByUrlAndNovelId(url, novelId)
}
