package com.novelrealm.mobile.di

import android.content.Context
import android.util.Log
import com.novelrealm.client.api.LibraryNewsApi
import com.novelrealm.client.api.SheetApi
import com.novelrealm.client.model.EditionResponse
import com.novelrealm.client.model.LibraryNovelEditionResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.BuildConfig
import com.novelrealm.mobile.core.data.chaptercache.CacheFolders
import com.novelrealm.mobile.core.data.chaptercache.ChapterCache
import com.novelrealm.mobile.core.data.chaptertext.ChapterTextSource
import com.novelrealm.mobile.core.data.library.cover.LibraryCoverHeaders
import com.novelrealm.mobile.core.data.library.refresh.EditionSiteCheck
import com.novelrealm.mobile.core.data.library.refresh.LibraryRefreshRepository
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateSettingsStore
import com.novelrealm.mobile.core.data.library.refresh.LibraryUpdateStore
import com.novelrealm.mobile.core.data.library.refresh.UpdateDevice
import com.novelrealm.mobile.core.data.migration.search.CandidateRepository
import com.novelrealm.mobile.core.data.migration.search.MigrationPickStore
import com.novelrealm.mobile.core.data.migration.settings.MigrationPreferencesStore
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.sheetreport.PendingSheetStore
import com.novelrealm.mobile.core.data.sheetreport.SheetLookupRepository
import com.novelrealm.mobile.core.data.sheetreport.SheetReportRepository
import com.novelrealm.mobile.core.data.sitenetwork.NetworkSettingsStore
import com.novelrealm.mobile.core.data.sitenetwork.SiteBrowsingStore
import com.novelrealm.mobile.core.data.sitetext.SiteChapterLists
import com.novelrealm.mobile.core.data.sitetext.SiteChapterText
import com.novelrealm.mobile.core.data.sitetext.SiteFirstChapterText
import com.novelrealm.mobile.core.data.sitetext.SiteLookup
import com.novelrealm.mobile.core.data.source.browse.SourceBrowseRepository
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.definition.SiteDefinition
import com.novelrealm.mobile.core.data.source.extensions.ExtensionListRepository
import com.novelrealm.mobile.core.data.source.globalsearch.GlobalSearchRepository
import com.novelrealm.mobile.core.data.source.index.ExtensionCatalog
import com.novelrealm.mobile.core.data.source.index.ExtensionFileStore
import com.novelrealm.mobile.core.data.source.index.ExtensionIndexRepository
import com.novelrealm.mobile.core.data.source.index.bundledExtensions
import com.novelrealm.mobile.core.data.source.online.HttpSource
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.data.source.registry.SourceFactory
import com.novelrealm.mobile.core.data.source.registry.SourceRegistry
import com.novelrealm.mobile.core.data.source.sheet.NovelSites
import com.novelrealm.mobile.core.data.source.sheet.SiteChapterSync
import com.novelrealm.mobile.core.data.source.sheet.SourceNovelRepository
import com.novelrealm.mobile.core.data.source.sources.SourceListRepository
import com.novelrealm.mobile.core.data.source.theme.KeiSource
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.sitenetwork.images.ImageCalls
import com.novelrealm.mobile.core.sitenetwork.images.SiteHosts
import com.novelrealm.mobile.core.sitenetwork.images.SourceClient
import com.novelrealm.mobile.core.sitenetwork.sites.SiteHeaders
import com.novelrealm.mobile.core.sitenetwork.sites.SiteNetwork
import com.novelrealm.mobile.core.sitenetwork.sites.SiteNetworkConfig
import com.novelrealm.mobile.core.sitenetwork.sites.SiteUserAgent
import com.novelrealm.mobile.core.sitenetwork.webview.WebViewSupport
import java.io.File
import java.time.Clock
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrl

private const val TEXT_LOG_TAG = "ChapterText"
private const val SOURCE_LOG_TAG = "Sources"
private const val SITE_LOG_TAG = "Sites"

/**
 * What reading the novel sites needs, apart from the API: the client of the sites with its network settings and what
 * the device keeps of the visits, the index of the extensions and the sources of those the member added, what Explorer
 * reads of them, and the text of the chapters read from the sites with its cache. The index and every source go
 * through that one client, so through its user agent, Cloudflare, cookies and budget per host. The client reads the
 * settings once, when built. The sheets of the novels read on the sites go to the API through [sheetApi], the reports
 * waiting per account of the [session].
 */
internal class ExtensionsGraph(
    context: Context,
    private val scope: CoroutineScope,
    sheetApi: () -> SheetApi,
    private val session: SessionStore,
) {

    private val appContext: Context = context.applicationContext

    val settingsStore: NetworkSettingsStore by lazy { NetworkSettingsStore(appContext, BuildConfig.DEBUG) }

    val network: SiteNetwork by lazy {
        val settings = settingsStore.settings.value
        val userAgent = SiteUserAgent(WebViewSupport::majorVersion) { settingsStore.settings.value.userAgent }
        val cache = File(appContext.cacheDir, "site_network_cache")
        val log: (String) -> Unit = { Log.d(SITE_LOG_TAG, it) }
        val verbose = log.takeIf { settings.verboseLogging }

        SiteNetwork(SiteNetworkConfig(appContext, cache, settings.doh, userAgent, verbose))
    }

    val browsingStore: SiteBrowsingStore by lazy {
        SiteBrowsingStore(appContext, network, Dispatchers.Main, Dispatchers.IO)
    }

    val sourcePreferencesStore: SourcePreferencesStore by lazy { SourcePreferencesStore(appContext) }

    val indexRepository: ExtensionIndexRepository by lazy {
        ExtensionIndexRepository(
            indexUrl = BuildConfig.EXTENSIONS_INDEX_URL.toHttpUrl(),
            client = network.client,
            store = ExtensionFileStore(File(appContext.noBackupFilesDir, "extensions")),
            bundled = bundledExtensions(appContext.assets),
            ioDispatcher = Dispatchers.IO,
        ).also { scope.followChromeFloor(it.catalog, network.userAgent) }
    }

    // Each source gives the registry of the hosts the budgets it declares, which every client of the sites then keeps;
    // a site whose source fails to build is left out and logged, as Mihon logs an extension that fails to load.
    val sourceRegistry: SourceRegistry by lazy {
        val factory = SourceFactory(
            network.client,
            File(appContext.cacheDir, "source_filters"),
            scope,
            budgets = network.rateLimits::limit,
            failures = { site, cause -> Log.e(SOURCE_LOG_TAG, "No source for the site ${site.key}", cause) },
        )

        val stubs: (SiteDefinition) -> Unit = { sourcePreferencesStore.rememberExtension(it.key, it.name, it.language) }

        SourceRegistry(indexRepository.catalog, sourcePreferencesStore.addedExtensions, factory, scope, stubs)
            .also { scope.registerSourceHeaders(it.sources, network.headers) }
    }

    // As Mihon's: the entries in the cache folder, which the system may clear, their indexes out of it.
    val chapterCache: ChapterCache by lazy {
        val folders = CacheFolders(File(appContext.cacheDir, "chapter_cache"),
            File(appContext.noBackupFilesDir, "chapter_cache"))

        ChapterCache(folders, scope, Dispatchers.IO)
    }

    val sourceListRepository by lazy { SourceListRepository(sourceRegistry, sourcePreferencesStore) }

    val extensionListRepository by lazy { ExtensionListRepository(indexRepository, sourcePreferencesStore) }

    val sourceBrowseRepository by lazy {
        SourceBrowseRepository(sourceRegistry, indexRepository, sourcePreferencesStore, Dispatchers.IO)
    }

    val globalSearchRepository by lazy {
        GlobalSearchRepository(sourceRegistry, sourcePreferencesStore, Dispatchers.IO)
    }

    val sourceNovelRepository by lazy {
        SourceNovelRepository(sourceBrowseRepository, sourceRegistry, Dispatchers.IO, scope)
    }

    /** The site the page of a novel of the server names, with its source when the member added its extension. */
    val novelSites by lazy { NovelSites(sourceRegistry, indexRepository, sourcePreferencesStore, Dispatchers.IO) }

    private val sheets by lazy(sheetApi)

    // Kept apart from what a backup restores, as the progress waiting to be sent: a report is of this device.
    val pendingSheets: PendingSheetStore by lazy {
        PendingSheetStore(File(appContext.noBackupFilesDir, "sheet_reports"), scope, Dispatchers.IO)
            .also(session::register)
    }

    /** The reporter of the sheets, behind the seam of the sources that report one, such as a migration. */
    val sheetReports: SheetReportRepository by lazy {
        SheetReportRepository(sheets, pendingSheets, Dispatchers.Default)
    }

    val sheetLookup: SheetLookupRepository by lazy {
        SheetLookupRepository(sheets, { sourceRegistry.siteOf(it)?.key }, scope)
    }

    /** The chapters the sites of a novel of the server list and it lacks, reported at the refresh of its page. */
    fun siteChapterSync(novelOf: suspend (Long) -> NovelDetailResponse?) =
        SiteChapterSync(novelOf, ::siteSource, sheetReports, Dispatchers.IO)

    /**
     * The update of the library: the [news] of the server first, then the sites of the editions it did not check
     * lately, each read through its source and reported as a sheet.
     */
    fun libraryRefresh(news: LibraryNewsApi, settings: LibraryUpdateSettingsStore, account: () -> Long?):
        LibraryRefreshRepository {
        val clock = Clock.systemDefaultZone()
        val store = LibraryUpdateStore({ File(appContext.noBackupFilesDir, "library_update") }, Dispatchers.IO)
        val sites = EditionSiteCheck(::siteSource, sheetReports, clock.zone)

        return LibraryRefreshRepository(news, sites, store, settings, UpdateDevice(account, clock, Dispatchers.IO))
    }

    val migrationPreferencesStore by lazy { MigrationPreferencesStore(appContext) }

    val migrationPickStore by lazy { MigrationPickStore() }

    val candidateRepository by lazy {
        CandidateRepository(sourceRegistry, indexRepository, globalSearchRepository, sourcePreferencesStore,
            Dispatchers.IO)
    }

    /**
     * The calls of the images, as Mihon's: those of a site through the client of its source, built on first use as for
     * a novel of the library, those of the API through [api].
     */
    fun imageCalls(api: Call.Factory): Call.Factory = ImageCalls(BuildConfig.BASE_URL.toHttpUrl().host, api,
        network.client, sourceClients(indexRepository.catalog, sourceRegistry::sourceOfSite))

    /**
     * The text of the chapters, read from the sites of their [editions] first and from the [server] when no source
     * reads it; the log tells which.
     */
    fun chapterTexts(server: ChapterTextSource, editions: suspend (Long) -> List<EditionResponse>): ChapterTextSource {
        val sites = SiteChapterText(SiteLookup(editions, ::siteSource), SiteChapterLists(chapterCache), Dispatchers.IO)

        return SiteFirstChapterText(sites, server, chapterCache) { Log.i(TEXT_LOG_TAG, it) }
    }

    /**
     * The headers of the covers of the library, by novel: those of the source of each novel's edition, the [editions]
     * of the library naming them, when the member added the extension of its site.
     */
    fun libraryCoverHeaders(editions: suspend () -> ApiResult<List<LibraryNovelEditionResponse>>) =
        LibraryCoverHeaders(editions, ::addedSiteSource, Dispatchers.IO)

    private suspend fun addedSiteSource(key: String): CatalogueSource? =
        if (key in sourcePreferencesStore.addedExtensions.value) siteSource(key) else null

    // The catalog is read from the disk if nothing read it yet; the WebView opens a page of the site with its headers.
    private suspend fun siteSource(key: String): CatalogueSource? {
        if (indexRepository.catalog.value == ExtensionCatalog.EMPTY) indexRepository.load()

        return sourceRegistry.sourceOfSite(key)?.also { source ->
            (source as? HttpSource)?.let { network.headers.register(it.baseUrl, it.headers) }
        }
    }
}

/** Keeps the Chrome version of the user agent at least at the floor the newest index of the extensions gives. */
internal fun CoroutineScope.followChromeFloor(catalog: StateFlow<ExtensionCatalog>, userAgent: SiteUserAgent) =
    catalog.onEach { userAgent.setChromeVersionFloor(it.userAgentChromeFloor) }.launchIn(this)

/**
 * The client, the headers and the address of the images of the source of the site at a host, that source built on
 * first use by [sourceOfSite]; the hosts of the sites of the [catalog] are read again when it changes.
 */
internal fun sourceClients(
    catalog: StateFlow<ExtensionCatalog>,
    sourceOfSite: (String) -> CatalogueSource?,
): (String) -> SourceClient? {
    val hosts = AtomicReference<Pair<ExtensionCatalog, SiteHosts>?>()

    return { host ->
        val current = catalog.value
        val known = hosts.get()?.takeIf { it.first === current }?.second
            ?: SiteHosts(current.sites.associate { it.key to listOf(it.baseUrl) + it.mirrors })
                .also { hosts.set(current to it) }

        (known.siteAt(host)?.let(sourceOfSite) as? HttpSource)?.let { source ->
            SourceClient(source.client, source.headers) { url -> (source as? KeiSource)?.imageUrl(url) ?: url }
        }
    }
}

/** Gives the WebView the headers of each source, so that it opens a page of a site as its source asks for it. */
internal fun CoroutineScope.registerSourceHeaders(
    sources: StateFlow<Map<Long, CatalogueSource>>,
    headers: SiteHeaders,
) = sources.onEach { current ->
    current.values.filterIsInstance<HttpSource>().forEach { headers.register(it.baseUrl, it.headers) }
}.launchIn(this)
