package com.novelrealm.mobile.core.data.source.browse

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.filter.FilterList
import com.novelrealm.mobile.core.data.source.index.ExtensionCatalog
import com.novelrealm.mobile.core.data.source.index.ExtensionIndexRepository
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.online.HttpSource
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.data.source.registry.SourceRegistry
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** As Mihon's browse: a page holds 25 novels, and Paging asks for the next one before the end shows. */
private const val PAGE_SIZE = 25

/** The registry builds the sources of a catalog just read on its own scope: a reopened screen waits for it. */
private val SOURCE_WAIT: Duration = 2.seconds

/**
 * The browse of one source, as Mihon's `BrowseSourceViewModel` reaches it: the source itself, the pages of a
 * listing, and the source used last, which the list of sources shows first.
 */
class SourceBrowseRepository(
    private val registry: SourceRegistry,
    private val index: ExtensionIndexRepository,
    private val preferences: SourcePreferencesStore,
    private val ioDispatcher: CoroutineDispatcher,
) {

    /**
     * The source of [sourceId], once the catalog at hand is read, as after the process was restored on this screen;
     * null when no extension the member added gives it.
     */
    suspend fun source(sourceId: Long): CatalogueSource? {
        registry.get(sourceId)?.let { return it }

        if (index.catalog.value == ExtensionCatalog.EMPTY) index.load()

        return withTimeoutOrNull(SOURCE_WAIT) { registry.sources.mapNotNull { it[sourceId] }.first() }
    }

    fun novels(source: CatalogueSource, listing: SourceListing): Flow<PagingData<SNovel>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE)) { SourcePagingSource(source, listing, ioDispatcher) }.flow

    fun markUsed(sourceId: Long) = preferences.setLastUsedSource(sourceId)

    /** The default filters of [source], which a source of a theme builds from the data its site gave, kept on disk. */
    suspend fun filters(source: CatalogueSource): FilterList = withContext(ioDispatcher) { source.getFilterList() }

    /** The address the WebView opens for [source], its home page. */
    fun homeUrl(source: CatalogueSource): String? = (source as? HttpSource)?.getHomeUrl()
}

/** The headers the covers of [this] source are asked with, as Mihon's covers go through their source. */
fun CatalogueSource.coverHeaders(): Map<String, String> =
    (this as? HttpSource)?.headers?.let { headers -> headers.names().associateWith { headers[it].orEmpty() } }.orEmpty()
