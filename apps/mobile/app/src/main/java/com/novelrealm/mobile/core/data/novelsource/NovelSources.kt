package com.novelrealm.mobile.core.data.novelsource

import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.registry.SourceRegistry
import com.novelrealm.mobile.core.data.sourcedb.SourceRepository
import com.novelrealm.mobile.core.data.sourcedb.StoredSource
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The site a novel of the phone reads from: the row of its source's family ([stored]), and the [source] built from the
 * site file, null for Mihon's stub source, whose novel opens with its rows but fetches nothing.
 */
data class NovelSite(val stored: StoredSource?, val source: CatalogueSource?) {
    val stub: Boolean get() = source == null

    /** The name the screens show: the source's, else the one its row kept, else its key. */
    val name: String? get() = source?.name ?: stored?.name?.ifBlank { null } ?: stored?.key
}

/**
 * Finds the source of a novel, as Mihon's source manager gives a manga's: the novel is stored under its family's
 * source, whose key is that of the family's first site. The index of the sites loads after the first screen at a cold
 * start, so a source not built yet is waited for a moment before the novel counts as a stub.
 */
class NovelSources(private val sources: SourceRepository, private val registry: SourceRegistry) {

    suspend fun of(novel: Novel): NovelSite {
        val stored = sources.getSource(novel.source)
        val source = registry.get(novel.source) ?: stored?.takeIf { it.installed }?.let { built(it.key) }

        return NovelSite(stored, source)
    }

    private suspend fun built(key: String): CatalogueSource? =
        withTimeoutOrNull(INDEX_WAIT) { registry.awaitSourceOfSite(key) }

    private companion object {
        val INDEX_WAIT = 3.seconds
    }
}
