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
// Modified for Novel Realm: the novel migrated is an entry of the server's library, known by the site key and the
// address of its edition, and its alternative titles are read from its source on the device before the search.
package com.novelrealm.mobile.core.data.migration.search

import com.novelrealm.mobile.core.data.migration.move.sameAddress
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.catalogue.getChapterList
import com.novelrealm.mobile.core.data.source.catalogue.getNovelDetails
import com.novelrealm.mobile.core.data.source.catalogue.sourceResult
import com.novelrealm.mobile.core.data.source.globalsearch.GlobalSearchRepository
import com.novelrealm.mobile.core.data.source.index.ExtensionCatalog
import com.novelrealm.mobile.core.data.source.index.ExtensionIndexRepository
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.data.source.registry.SourceRegistry
import com.novelrealm.mobile.core.data.source.sources.SourceEntry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** A source a migration may search, and whether the member hid it from Explorer: Mihon's disabled sources. */
data class TargetSource(val entry: SourceEntry, val hidden: Boolean)

/** A novel of the library on its way to another source: its title, and the site and address of its edition. */
data class MigratedNovel(val novelId: Long, val title: String, val siteKey: String, val address: String)

/** How a target source is searched: Mihon's deep search, and the words the member added to every query. */
data class CandidateSearch(val deep: Boolean, val extraQuery: String?)

/** A novel of a target source that may take the place of the one migrated, with the chapters its source lists. */
data class Candidate(val sourceId: Long, val sourceName: String, val novel: SNovel, val chapters: List<SChapter>) {

    /** The highest number among the chapters, null when the source numbers none. */
    val latestNumber: Float? get() = chapters.map { it.chapterNumber }.filter { it >= 0f }.maxOrNull()
}

/**
 * The search of the target sources of a migration, on the device: the sources a migration may search, the titles of
 * the novel, the smart search of one source, and the details and chapters of what it found, as Mihon reads them
 * before showing a match.
 */
class CandidateRepository(
    private val registry: SourceRegistry,
    private val index: ExtensionIndexRepository,
    private val globalSearch: GlobalSearchRepository,
    private val preferences: SourcePreferencesStore,
    private val ioDispatcher: CoroutineDispatcher,
) {

    /**
     * Mihon's sources of a migration: those of the added extensions in the enabled languages, hidden ones included,
     * each marked pinned or hidden, once the index is read.
     */
    suspend fun targetSources(): List<TargetSource> {
        if (index.catalog.value == ExtensionCatalog.EMPTY) index.load()

        val languages = preferences.enabledLanguages.value
        val pinned = preferences.pinnedSources.value
        val hidden = preferences.hiddenSources.value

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
        val action: SearchAction = { query -> globalSearch.search(sourceId, query) }
        val found = sourceResult {
            if (mode.deep) engine.deepSearch(action, titles) else engine.regularSearch(action, titles)
        }.getOrNull() ?: return null

        val sameEdition = registry.siteOf(sourceId)?.key == novel.siteKey && sameAddress(found.url, novel.address)

        return if (sameEdition) null else candidate(sourceId, found)
    }

    /** The first page of [query] on the source [sourceId], for the manual search of a migration. */
    suspend fun searchSource(sourceId: Long, query: String): List<SNovel> = globalSearch.search(sourceId, query)

    /** The filter of the sources with results, which the manual search shares with the global search, as in Mihon. */
    val hasResultsOnly: StateFlow<Boolean> get() = globalSearch.hasResultsOnly

    fun toggleHasResultsOnly() = globalSearch.toggleHasResultsOnly()

    /** [novel] of the source [sourceId] with its details and its chapters; null once the source is gone. */
    suspend fun candidate(sourceId: Long, novel: SNovel): Candidate? {
        val source: CatalogueSource = registry.get(sourceId) ?: return null
        val details = sourceResult { withContext(ioDispatcher) { source.getNovelDetails(novel) } }.getOrNull()
            ?.copy(url = novel.url) ?: novel
        val chapters = sourceResult { withContext(ioDispatcher) { source.getChapterList(details) } }
            .getOrDefault(emptyList())

        return Candidate(sourceId, source.name, details, chapters)
    }
}
