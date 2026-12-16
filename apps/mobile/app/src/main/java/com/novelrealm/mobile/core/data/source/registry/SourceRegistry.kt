// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/source/AndroidSourceManager.kt and
// domain/src/main/java/tachiyomi/domain/source/service/SourceManager.kt.
// Modified for Novel Realm: the sources built from the site files of the extensions the member added rather than
// loaded from installed APKs; of the stub sources of the extensions removed only their name and language, which
// [stubs] keeps as Mihon's table of stub sources, since no class of the app reads a site whose file left the index;
// the source of any site at hand for the chapters of the library.
package com.novelrealm.mobile.core.data.source.registry

import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.definition.ThemeDefinition
import com.novelrealm.mobile.core.data.source.index.ExtensionCatalog
import com.novelrealm.mobile.core.data.source.index.ExtensionIcon
import com.novelrealm.mobile.core.data.source.online.HttpSource
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn

/**
 * Mihon's source manager: the sources of the extensions the member added, by id. A source is built once per revision
 * of its site file and of its theme file, however many callers ask for it at once, so that its client and its filters
 * outlive a refresh of the index that did not change them. Each site added is told to [stubs], so that its name
 * outlives its file, as Mihon registers a stub source for every source it loads.
 */
class SourceRegistry(
    private val catalog: StateFlow<ExtensionCatalog>,
    addedExtensions: StateFlow<Set<String>>,
    private val factory: SourceFactory,
    scope: CoroutineScope,
    stubs: (SiteDefinition) -> Unit = {},
) {
    private val built = ConcurrentHashMap<String, BuiltSource>()

    val sources: StateFlow<Map<Long, CatalogueSource>> = combine(catalog, addedExtensions) { current, added ->
        val sites = current.sites.filter { it.key in added }.onEach(stubs)

        sites.mapNotNull { sourceOf(it, current.themes) }.associateBy { it.id }
    }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /**
     * The logo of each source by its id, that of its site in the catalog: a logo downloaded after its site file changes
     * no source, so it comes apart from [sources].
     */
    val icons: Flow<Map<Long, ExtensionIcon>> = combine(sources, catalog) { current, latest ->
        current.keys.mapNotNull { id -> siteOf(id)?.let { latest.icons[it.key] }?.let { id to it } }.toMap()
    }.distinctUntilChanged()

    fun get(sourceId: Long): CatalogueSource? = sources.value[sourceId]

    fun getCatalogueSources(): List<CatalogueSource> = sources.value.values.toList()

    fun getOnlineSources(): List<HttpSource> = sources.value.values.filterIsInstance<HttpSource>()

    /** The site file the source [sourceId] was built from, whose key the server knows the source by. */
    fun siteOf(sourceId: Long): SiteDefinition? = built.values.firstOrNull { it.source.id == sourceId }?.site

    /** The logo of the site of the source [sourceId], null when its site has none at hand. */
    fun iconOf(sourceId: Long): ExtensionIcon? = siteOf(sourceId)?.let { catalog.value.icons[it.key] }

    /**
     * The source of the site [key] of the catalog, whether the member added its extension or not: the novels of the
     * library read their chapters from the sites the server read them from, which the member never added.
     */
    fun sourceOfSite(key: String): CatalogueSource? = catalog.value.sourceOf(key)

    /** The source of the site [key], waited for until the catalog holds the site, as it does once the index loads. */
    suspend fun awaitSourceOfSite(key: String): CatalogueSource = catalog.mapNotNull { it.sourceOf(key) }.first()

    private fun ExtensionCatalog.sourceOf(key: String): CatalogueSource? =
        sites.firstOrNull { it.key == key }?.let { sourceOf(it, themes) }

    // The reader, the update of the library and the downloads may ask for one site at once: the source is built
    // under the lock of its key, so that they share one client and one budget.
    private fun sourceOf(site: SiteDefinition, themes: List<ThemeDefinition>): CatalogueSource? {
        val theme = site.theme?.let { key -> themes.firstOrNull { it.key == key } }

        return built.compute(site.key) { _, kept ->
            kept?.takeIf { it.site == site && it.theme == theme }
                ?: factory.create(site, themes)?.let { BuiltSource(site, theme, it) }
        }?.source
    }
}

/** A source built, and the site file and theme file it was built from. */
private data class BuiltSource(val site: SiteDefinition, val theme: ThemeDefinition?, val source: CatalogueSource)
