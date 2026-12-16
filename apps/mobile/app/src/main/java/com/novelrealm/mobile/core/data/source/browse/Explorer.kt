package com.novelrealm.mobile.core.data.source.browse

import com.novelrealm.mobile.core.data.migration.search.CandidateRepository
import com.novelrealm.mobile.core.data.migration.search.CandidateRows
import com.novelrealm.mobile.core.data.source.globalsearch.GlobalSearchRepository
import kotlinx.coroutines.CoroutineDispatcher

/**
 * The wiring of Explorer on the phone's database: the browse of a source, the global search and the search of a
 * migration, each storing what the sites list as rows of the phone, and the long press of a cover. Each part is made
 * when first used.
 */
class Explorer(
    private val sites: BrowsedSites,
    private val rows: BrowsedRows,
    private val favorites: FavoriteRows,
    private val candidates: CandidateRows,
    private val ioDispatcher: CoroutineDispatcher,
) {

    val sourceBrowseRepository by lazy { SourceBrowseRepository(sites, rows, ioDispatcher) }

    val globalSearchRepository by lazy {
        GlobalSearchRepository(sites.registry, sites.preferences, rows, ioDispatcher)
    }

    val candidateRepository by lazy { CandidateRepository(sites, globalSearchRepository, candidates, ioDispatcher) }

    val browseFavoriteRepository by lazy { BrowseFavoriteRepository(favorites, ioDispatcher) }
}
