// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/mihon/feature/migration/list/MigrationListViewModel.kt
// (searchSource, useMangaForMigration).
// Modified for Novel Realm: the novel migrated is known by the site key and the address of its edition, and its
// alternative titles are read from its source on the device before the search; a match is stored through
// NetworkToLocalNovel, then its details and its chapters are read into the phone's database, as Mihon's
// updateMangaFromRemote does, the details too so that the match shows the site's cover and titles.
package com.novelrealm.mobile.core.data.migration.search

import com.novelrealm.mobile.core.data.chapterlookup.GetChapterSummaryByNovelId
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novelchange.RemoteFetch
import com.novelrealm.mobile.core.data.novelchange.UpdateNovelFromRemote
import com.novelrealm.mobile.core.data.novellookup.NetworkToLocalNovel
import com.novelrealm.mobile.core.data.novellookup.toDomainNovel
import com.novelrealm.mobile.core.data.source.browse.BrowsedSites
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.catalogue.getNovelDetails
import com.novelrealm.mobile.core.data.source.catalogue.sourceResult
import com.novelrealm.mobile.core.data.source.globalsearch.GlobalSearchRepository
import com.novelrealm.mobile.core.data.source.index.ExtensionCatalog
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.novel.urlWithoutDomain
import com.novelrealm.mobile.core.data.source.sources.SourceEntry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** A source a migration may search, and whether the member hid it from Explorer: Mihon's disabled sources. */
data class TargetSource(val entry: SourceEntry, val hidden: Boolean)

/** A novel of the library on its way to another source: its title, and the site and address of its edition. */
data class MigratedNovel(val novelId: Long, val title: String, val siteKey: String, val address: String)

/** How a target source is searched: Mihon's deep search, and the words the member added to every query. */
data class CandidateSearch(val deep: Boolean, val extraQuery: String?)

/**
 * A novel of a target source that may take the place of the one migrated, as a row of the phone: how many chapters
 * its source lists, and the highest number among them, null when the source numbers none.
 */
data class Candidate(
    val sourceId: Long,
    val sourceName: String,
    val novel: Novel,
    val chapterCount: Long,
    val latestNumber: Double?,
)

/** What a match is stored and read with: Mihon's networkToLocalManga, updateMangaFromRemote and chapter summary. */
class CandidateRows(
    val networkToLocalNovel: NetworkToLocalNovel,
    val updateNovelFromRemote: UpdateNovelFromRemote,
    val getChapterSummary: GetChapterSummaryByNovelId,
)

/**
 * The search of the target sources of a migration, on the device: the sources a migration may search, the titles of
 * the novel, the smart search of one source, and the details and chapters of what it found, as Mihon reads them
 * before showing a match.
 */
class CandidateRepository(
    sites: BrowsedSites,
    private val globalSearch: GlobalSearchRepository,
    private val rows: CandidateRows,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private val registry = sites.registry
    private val index = sites.index
    private val preferences = sites.preferences

    /**
     * Mihon's sources of a migration: those of the added extensions in the enabled languages, hidden ones included,
     * each marked pinned or hidden, once the index is read.
     */
    suspend fun targetSources(): List<TargetSource> {
        if (index.catalog.value == ExtensionCatalog.EMPTY) index.load()

        val languages = preferences.enabledLanguages.get()
        val pinned = preferences.pinnedSources.get()
        val hidden = preferences.disabledSources.get()

        return registry.getCatalogueSources().filter { it.lang in languages }.map { source ->
            val id = source.id.toString()
            val entry = SourceEntry(source.id, source.name, source.lang, source.supportsLatest, id in pinned,
                icon = registry.iconOf(source.id))

            TargetSource(entry, hidden = id in hidden)
        }
    }

    /** The name the index gives the site [key], the key itself when the index lists no such site. */
    suspend fun siteName(key: String): String {
        if (index.catalog.value == ExtensionCatalog.EMPTY) index.load()

        return index.catalog.value.sites.firstOrNull { it.key == key }?.name ?: key
    }

    /**
     * The title of [novel] and the alternative titles its source lists, read from the site of its edition whether the
     * member added that extension or not; the title alone when no source reads the site or the site fails.
     */
    suspend fun titlesOf(novel: MigratedNovel): List<String> {
        if (index.catalog.value == ExtensionCatalog.EMPTY) index.load()

        val source = registry.sourceOfSite(novel.siteKey)
        val details = source?.let { site ->
            sourceResult { withContext(ioDispatcher) { site.getNovelDetails(SNovel(novel.address, novel.title)) } }
                .getOrNull()
        }

        return (listOf(novel.title) + details?.altTitles.orEmpty()).map(String::trim).filter(String::isNotEmpty)
            .distinct()
    }

    /**
     * The novel of the source [sourceId] that stands for [novel], searched by its [titles]; null when the source finds
     * none, fails, or finds the very edition migrated.
     */
    suspend fun search(novel: MigratedNovel, titles: List<String>, sourceId: Long, mode: CandidateSearch): Candidate? {
        val engine = SmartSearchEngine(mode.extraQuery, ioDispatcher)
        val action: SearchAction = { query -> globalSearch.searchSite(sourceId, query) }
        val found = sourceResult {
            if (mode.deep) engine.deepSearch(action, titles) else engine.regularSearch(action, titles)
        }.getOrNull() ?: return null

        val sameEdition = registry.siteOf(sourceId)?.key == novel.siteKey &&
            urlWithoutDomain(found.url) == urlWithoutDomain(novel.address)

        return if (sameEdition) null else candidate(sourceId, found)
    }

    /** The first page of [query] on the source [sourceId] as rows of the phone, for the manual search. */
    suspend fun searchSource(sourceId: Long, query: String): List<Novel> = globalSearch.search(sourceId, query)

    /** The filter of the sources with results, which the manual search shares with the global search, as in Mihon. */
    val hasResultsOnly: Flow<Boolean> get() = globalSearch.hasResultsOnly

    fun toggleHasResultsOnly() = globalSearch.toggleHasResultsOnly()

    /**
     * [novel] of the source [sourceId] stored as a row of the phone, with its details and its chapters read from its
     * site when it answers; null once the source is gone.
     */
    suspend fun candidate(sourceId: Long, novel: SNovel): Candidate? {
        val source: CatalogueSource = registry.get(sourceId) ?: return null
        val local = rows.networkToLocalNovel(novel.toDomainNovel(sourceId))

        return candidate(source, local)
    }

    /** Mihon's useMangaForMigration: the novel [local] of [source], read again from its site when it answers. */
    private suspend fun candidate(source: CatalogueSource, local: Novel): Candidate {
        val fetch = RemoteFetch(local, source, fetchDetails = true, fetchChapters = true)
        val stored = sourceResult { withContext(ioDispatcher) { rows.updateNovelFromRemote(fetch).novel } }
            .getOrDefault(local)
        val summary = rows.getChapterSummary.await(stored.id)

        return Candidate(source.id, source.name, stored, summary.chapterCount, summary.latestChapterNumber)
    }
}
