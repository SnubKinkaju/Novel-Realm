// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/domain/manga/interactor/UpdateManga.kt.
// Modified for Novel Realm: manga renamed novel; the day of the check carries its window; the repository's failures
// propagate rather than turning into false.
package com.novelrealm.mobile.core.data.novelchange

import com.novelrealm.mobile.core.data.library.schedule.FetchDay
import com.novelrealm.mobile.core.data.library.schedule.FetchInterval
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.data.novel.NovelUpdate
import kotlin.time.Clock

class UpdateNovel(
    private val novelRepository: NovelRepository,
    private val fetchInterval: FetchInterval,
    private val clock: Clock = Clock.System,
) {

    suspend fun await(novelUpdate: NovelUpdate) = novelRepository.update(novelUpdate)

    suspend fun awaitAll(novelUpdates: List<NovelUpdate>) = novelRepository.updateAll(novelUpdates)

    suspend fun awaitUpdateFetchInterval(novel: Novel, day: FetchDay = FetchDay.now()) =
        novelRepository.update(fetchInterval.withFetchInterval(novel, day))

    /** The fetch interval and the time the chapter list last changed, in one write. */
    suspend fun awaitUpdateFetchIntervalAndLastUpdate(novel: Novel, day: FetchDay, foundRelease: Boolean) =
        novelRepository.update(fetchInterval.withFetchInterval(novel, day, foundRelease).apply {
            lastUpdate = clock.now()
        })

    suspend fun awaitUpdateCoverLastModified(novelId: Long) =
        novelRepository.update(NovelUpdate(novelId) { coverLastModified = clock.now() })

    suspend fun awaitUpdateFavorite(novelId: Long, favorite: Boolean) =
        novelRepository.update(NovelUpdate(novelId) { favoriteAt = if (favorite) clock.now() else null })
}
