// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/globalsearch/
// SearchViewModel.kt (getEnabledSources, getSelectedSources and the search of one source).
// Modified for Novel Realm: the sources of the added extensions, and the first page of each source as the site gives
// it, with no local copy.
package com.novelrealm.mobile.core.data.source.globalsearch

import com.novelrealm.mobile.core.data.source.browse.coverHeaders
import com.novelrealm.mobile.core.data.source.browse.siteCache
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.http.uncachedUnlessKept
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.data.source.registry.SourceRegistry
import com.novelrealm.mobile.core.data.source.sources.SourceEntry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** As Mihon: five sources are searched at once, the others wait for a free place. */
private const val PARALLEL_SEARCHES = 5

/**
 * The search of every source at once, as Mihon's global search: the sources of the enabled languages that are not
 * hidden, the pinned ones first. Each search also passes the limiter of its host, in the client of the sites.
 */
class GlobalSearchRepository(
    private val registry: SourceRegistry,
    private val preferences: SourcePreferencesStore,
    ioDispatcher: CoroutineDispatcher,
) {
    private val searches = ioDispatcher.limitedParallelism(PARALLEL_SEARCHES)

    /** The sources a search reaches, only the pinned ones when [pinnedOnly], as Mihon's default. */
    fun sources(pinnedOnly: Boolean): List<SourceEntry> {
        val languages = preferences.enabledLanguages.value
        val hidden = preferences.hiddenSources.value
        val pinned = preferences.pinnedSources.value

        return registry.getCatalogueSources()
            .filter { it.lang in languages && it.id.toString() !in hidden }
            .map { SourceEntry(it.id, it.name, it.lang, it.supportsLatest, pinned = it.id.toString() in pinned) }
            .filter { !pinnedOnly || it.pinned }
            .sortedWith(compareBy({ !it.pinned }, { "${it.name.lowercase()} (${it.lang})" }))
    }

    /** The headers the covers of the source [sourceId] are asked with. */
    fun coverHeaders(sourceId: Long): Map<String, String> = registry.get(sourceId)?.coverHeaders().orEmpty()

    /** Mihon's filter of a global search that shows only the sources with results, kept from one search to the next. */
    val hasResultsOnly: StateFlow<Boolean> get() = preferences.hasResultsOnly

    fun toggleHasResultsOnly() = preferences.setHasResultsOnly(!preferences.hasResultsOnly.value)

    /**
     * The first page of [query] on the source [sourceId], with its default filters; a search that failed or found
     * nothing leaves no answer in the cache of the site, so that the next search asks it again.
     */
    suspend fun search(sourceId: Long, query: String): List<SNovel> {
        val source: CatalogueSource = checkNotNull(registry.get(sourceId)) { "The source $sourceId was removed" }

        return withContext(searches) {
            uncachedUnlessKept(source.siteCache(), List<SNovel>::isNotEmpty) {
                source.getSearchNovel(1, query, source.getFilterList()).novels
            }
        }
    }
}
