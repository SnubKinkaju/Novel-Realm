// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/mihon/domain/source/interactor/UpdateMangaFromRemote.kt.
// Modified for Novel Realm: manga renamed novel; the caller names the source; the details come from the site's details
// call and the chapters from its paged list, through SyncChaptersWithSource; a failure propagates rather than being
// wrapped in a Result; no download folder to rename, downloads being named by address; a custom cover is the novel's
// user_cover rather than a file looked for.
package com.novelrealm.mobile.core.data.novelchange

import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.chaptersync.ChapterSyncInput
import com.novelrealm.mobile.core.data.chaptersync.SyncChaptersWithSource
import com.novelrealm.mobile.core.data.cover.CoverCache
import com.novelrealm.mobile.core.data.library.schedule.FetchDay
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novel.NovelRemoteUpdate
import com.novelrealm.mobile.core.data.novel.NovelRepository
import com.novelrealm.mobile.core.data.novellookup.toSNovel
import com.novelrealm.mobile.core.data.source.catalogue.Source
import com.novelrealm.mobile.core.data.source.catalogue.getNovelDetails
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.preference.library.LibraryPreferences
import kotlin.time.Clock

/** What to fetch of [novel] from [source]: its details, its chapters or both. */
data class RemoteFetch(
    val novel: Novel,
    val source: Source,
    val fetchDetails: Boolean = false,
    val fetchChapters: Boolean = false,
    val manualFetch: Boolean = false,
    val day: FetchDay? = null,
)

/** The novel as it is stored after the fetch, and the chapters to announce. */
data class RemoteNovelUpdate(val novel: Novel, val newChapters: List<Chapter>)

class UpdateNovelFromRemote(
    private val novelRepository: NovelRepository,
    private val syncChaptersWithSource: SyncChaptersWithSource,
    private val libraryPreferences: LibraryPreferences,
    private val coverCache: CoverCache,
    private val clock: Clock = Clock.System,
) {

    suspend operator fun invoke(fetch: RemoteFetch): RemoteNovelUpdate {
        if (fetch.fetchDetails) {
            awaitUpdateFromSource(fetch.novel, fetch.source.getNovelDetails(fetch.novel.toSNovel()), fetch.manualFetch)
        }

        val newChapters = if (fetch.fetchChapters) {
            syncChaptersWithSource.await(ChapterSyncInput(fetch.novel, fetch.source, fetch.manualFetch, fetch.day))
        } else {
            emptyList()
        }

        return RemoteNovelUpdate(novelRepository.getNovelById(fetch.novel.id), newChapters)
    }

    private suspend fun awaitUpdateFromSource(local: Novel, remote: SNovel, manualFetch: Boolean) {
        // A library novel keeps the title it was added under, unless the member asked for the sites' titles
        val keepsTitle = local.favorite && !libraryPreferences.updateNovelTitles.get()
        val title = remote.title.takeIf { it.isNotEmpty() && !keepsTitle }
        val coverLastModified = when {
            // Never refresh a cover from an empty address, so as not to lose the one there is
            remote.thumbnailUrl.isNullOrEmpty() -> null
            !manualFetch && local.thumbnailUrl == remote.thumbnailUrl -> null
            // The cover kept for the library is the old one: it goes, and a custom cover stays in its place
            local.customCover != null -> {
                coverCache.deleteFromCache(local)
                null
            }
            else -> {
                coverCache.deleteFromCache(local)
                clock.now()
            }
        }

        novelRepository.updateRemote(NovelRemoteUpdate(
            id = local.id,
            title = title,
            author = remote.author,
            artist = remote.artist,
            description = remote.description,
            genre = remote.genres,
            altTitles = remote.altTitles,
            status = remote.status.ordinal.toLong(),
            thumbnailUrl = remote.thumbnailUrl?.takeIf { it.isNotEmpty() },
            updateStrategy = remote.updateStrategy,
            memo = remote.memo,
            initialized = true,
            coverLastModified = coverLastModified,
        ))
    }
}
