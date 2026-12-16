// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, domain/src/main/java/tachiyomi/domain/manga/interactor/GetManga.kt.
// Modified for Novel Realm: manga renamed novel; the novel of an id that holds none is null without a log, the
// repository's failures propagating; the flow of a novel by address keeps a novel the source lists as its family.
package com.novelrealm.mobile.core.data.novellookup

import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novel.NovelRepository
import kotlinx.coroutines.flow.Flow

class GetNovel(private val novelRepository: NovelRepository) {

    suspend fun await(id: Long): Novel? = novelRepository.getNovelOrNull(id)

    fun subscribe(id: Long): Flow<Novel> = novelRepository.subscribeNovel(id)

    /** The novel at [url] of [sourceId], which must be the source of the site's family, as the rows store it. */
    fun subscribe(url: String, sourceId: Long): Flow<Novel?> =
        novelRepository.subscribeNovelByUrlAndSourceId(url, sourceId)
}
