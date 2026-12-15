package com.novelrealm.mobile.core.data.source.sheet

import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.data.source.browse.coverHeaders
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.index.ExtensionCatalog
import com.novelrealm.mobile.core.data.source.index.ExtensionIndexRepository
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.online.HttpSource
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.data.source.registry.SourceRegistry
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The registry builds the sources of a catalog just read on its own scope: the page waits as the browse does. */
private val SOURCE_WAIT: Duration = 2.seconds

/**
 * The site of a novel of the server, as Mihon's page names the source of a manga: [installed] when the member added
 * its extension, which gives the [sourceId] a genre is searched in, the [webUrl] of the novel and the [coverHeaders]
 * its cover is asked with, as Mihon's covers go through their source; otherwise only the [name] shows, with Mihon's
 * warning of a source that is not installed.
 */
data class NovelSite(val sourceId: Long?, val name: String, val installed: Boolean, val webUrl: String?,
    val coverHeaders: Map<String, String> = emptyMap())

/** Finds the site of the first edition of a novel among the sources of the extensions the member added. */
class NovelSites(
    private val registry: SourceRegistry,
    private val index: ExtensionIndexRepository,
    private val preferences: SourcePreferencesStore,
    private val ioDispatcher: CoroutineDispatcher,
) {

    suspend fun of(novel: NovelDetailResponse): NovelSite? = withContext(ioDispatcher) {
        val edition = novel.editions.firstOrNull() ?: return@withContext null

        if (index.catalog.value == ExtensionCatalog.EMPTY) index.load()

        val listed = index.catalog.value.sites.firstOrNull { it.key == edition.source }
        val source = listed?.takeIf { it.key in preferences.addedExtensions.value }?.let { addedSource(it.key) }
        val webUrl = (source as? HttpSource)?.getNovelUrl(SNovel(edition.address, novel.title))

        // A site that left the index keeps the name it had when the member added it, as Mihon's stub source.
        val name = source?.name ?: listed?.name ?: preferences.extensionStub(edition.source)?.name ?: edition.source

        NovelSite(source?.id, name, installed = source != null, webUrl, source?.coverHeaders().orEmpty())
    }

    private suspend fun addedSource(key: String): CatalogueSource? = withTimeoutOrNull(SOURCE_WAIT) {
        registry.sources.mapNotNull { sources -> sources.values.firstOrNull { registry.siteOf(it.id)?.key == key } }
            .first()
    }
}
