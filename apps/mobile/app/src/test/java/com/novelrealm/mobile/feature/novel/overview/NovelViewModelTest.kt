package com.novelrealm.mobile.feature.novel.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.api.EditionChapterApi
import com.novelrealm.client.model.EditionChapterResponse
import com.novelrealm.client.model.EditionChaptersRequest
import com.novelrealm.client.model.EditionChaptersResponse
import com.novelrealm.mobile.core.data.category.CategoryRepository
import com.novelrealm.mobile.core.data.category.GetCategories
import com.novelrealm.mobile.core.data.category.NovelCategoryRepository
import com.novelrealm.mobile.core.data.category.SetNovelCategories
import com.novelrealm.mobile.core.data.chapterlookup.GetChaptersByNovelId
import com.novelrealm.mobile.core.data.chaptermark.SetReadStatus
import com.novelrealm.mobile.core.data.chaptermark.UpdateChapter
import com.novelrealm.mobile.core.data.chaptersync.ChapterSyncHarness
import com.novelrealm.mobile.core.data.chaptersync.FLOW_START
import com.novelrealm.mobile.core.data.cover.CoverCache
import com.novelrealm.mobile.core.data.download.DownloadTestbed
import com.novelrealm.mobile.core.data.download.TEST_SOURCE_ID
import com.novelrealm.mobile.core.data.download.listing.ChapterDownloads
import com.novelrealm.mobile.core.data.download.queue.Download
import com.novelrealm.mobile.core.data.library.favorite.GetDuplicateLibraryNovel
import com.novelrealm.mobile.core.data.library.favorite.ToggleFavorite
import com.novelrealm.mobile.core.data.library.schedule.FetchInterval
import com.novelrealm.mobile.core.data.link.LinkJobRepository
import com.novelrealm.mobile.core.data.link.LinkRepository
import com.novelrealm.mobile.core.data.link.LinkRequests
import com.novelrealm.mobile.core.data.link.LinkSession
import com.novelrealm.mobile.core.data.novel.LibraryRepository
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novel.NovelUpdate
import com.novelrealm.mobile.core.data.novelchange.SetNovelChapterFlags
import com.novelrealm.mobile.core.data.novelchange.SetNovelDefaultChapterFlags
import com.novelrealm.mobile.core.data.novelchange.UpdateNovel
import com.novelrealm.mobile.core.data.novelchange.UpdateNovelFromRemote
import com.novelrealm.mobile.core.data.novelchange.UpdateNovelNotes
import com.novelrealm.mobile.core.data.novelpage.ChapterMarkRepository
import com.novelrealm.mobile.core.data.novelpage.NovelEditRepository
import com.novelrealm.mobile.core.data.novelpage.NovelInteractors
import com.novelrealm.mobile.core.data.novelpage.NovelPageRepository
import com.novelrealm.mobile.core.data.novelpage.NovelRefreshRepository
import com.novelrealm.mobile.core.data.novelpage.NovelServer
import com.novelrealm.mobile.core.data.novelsource.NovelSite
import com.novelrealm.mobile.core.data.serverlist.ServerChapterList
import com.novelrealm.mobile.core.data.serverlist.ServerLookup
import com.novelrealm.mobile.core.data.source.PagedSource
import com.novelrealm.mobile.core.data.source.catalogue.CatalogueSource
import com.novelrealm.mobile.core.data.source.catalogue.Source
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.FAVORITE_TIME
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.networkNovel
import com.novelrealm.mobile.core.database.novel
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.preference.library.LibraryPreferences.ChapterSwipe
import com.novelrealm.mobile.core.ui.opening.RoutePreparation
import com.novelrealm.mobile.feature.novel.chapters.ChapterListItem
import com.novelrealm.mobile.feature.novel.chapters.NovelChapterList
import com.novelrealm.mobile.feature.novel.download.DownloadAmount
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.unusedApi
import java.math.BigDecimal
import kotlin.coroutines.ContinuationInterceptor
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val CHIKARI_CHAPTERS = 1_432
private const val MARKED_AT_ONCE = 100
private const val PAGE_MILLIS = 100L

/** A paged site as the catalogue of a source. */
private class PagedCatalogue(private val paged: PagedSource) : CatalogueSource, Source by paged {
    override val lang: String get() = paged.lang
}

/** The server's list of an edition: the chapters of [numbers], in one page. */
private class FakeEditions(private val numbers: IntRange) : EditionChapterApi {
    override suspend fun chaptersAfter(editionChaptersRequest: EditionChaptersRequest): List<EditionChaptersResponse> {
        val edition = editionChaptersRequest.editions.single().editionId
        val chapters = numbers.map {
            EditionChapterResponse("/chapter/$it", 500L + it, "Chapter $it", BigDecimal(it), it, null,
                FLOW_START.toString())
        }

        return listOf(EditionChaptersResponse(chapters, edition, more = false))
    }
}

/** The repositories of the novel page on a database in memory, the site [source], signed in or not. */
private class NovelPageFixture(val harness: ChapterSyncHarness, scope: CoroutineScope, background: CoroutineScope,
    page: PageSetup) {
    val links = LinkRepository(harness.fixture.handler)
    val pages: NovelPageRepository
    val edits: NovelEditRepository
    val marks: ChapterMarkRepository
    val refresh: NovelRefreshRepository
    var syncRequests = 0
    val covers = CoverCache { createTempDirectory().toFile() }

    /** The downloads over the page's database, run in the test's background. */
    val downloads = DownloadTestbed.over(harness.fixture, background, page.worker)
    val downloadedOnly = MutableStateFlow(false)

    init {
        val handler = harness.fixture.handler
        val library = harness.preferences
        val categories = CategoryRepository(handler)
        val novelCategories = NovelCategoryRepository(handler)
        val updateNovel = UpdateNovel(harness.novels, FetchInterval(GetChaptersByNovelId(harness.chapters)),
            harness.clock)
        val getCategories = GetCategories(categories, novelCategories)
        val setCategories = SetNovelCategories(novelCategories)
        val flags = SetNovelChapterFlags(harness.novels)
        val interactors = NovelInteractors(
            ToggleFavorite(updateNovel, GetDuplicateLibraryNovel(LibraryRepository(handler)), getCategories,
                setCategories, library, covers),
            SetReadStatus(harness.chapters), UpdateChapter(harness.chapters), flags,
            SetNovelDefaultChapterFlags(library, flags, LibraryRepository(handler)), UpdateNovelNotes(harness.novels),
            updateNovel, getCategories, setCategories,
            UpdateNovelFromRemote(harness.novels, harness.sync, library, CoverCache { createTempDirectory().toFile() }),
            harness.sync, harness.insertServerChapters)
        // The lane stays asleep: a test never reaches WorkManager.
        val requests = LinkRequests(LinkJobRepository(handler), LinkSession(handler, MutableStateFlow(false)),
            { _, _ -> error("The lane never runs signed out") }, harness.clock)
        val server = NovelServer(ServerChapterList(page.editions, harness.insertServerChapters),
            ServerLookup(unusedApi(), links, harness.clock), links, requests, MutableStateFlow(page.signedIn)) {
            syncRequests++
        }

        pages = NovelPageRepository(harness.novels, harness.chapters, links, { NovelSite(null, page.source) }, library,
            page.worker)
        edits = NovelEditRepository(interactors, harness.novels, requests, scope, harness.clock)

        val listing = ChapterDownloads(downloads.manager, downloadedOnly)

        marks = ChapterMarkRepository(interactors, library) { listing }
        refresh = NovelRefreshRepository(interactors, server, harness.clock, page.io ?: page.worker)
    }

    fun viewModel(novelId: Long, fromSource: Boolean = false) = NovelViewModel(
        SavedStateHandle(mapOf("novelId" to novelId, "fromSource" to fromSource)), pages, edits, marks, refresh)
}

/** What the page reads beyond the database: the site, the server's list, the sign-in, and its worker. */
private data class PageSetup(
    val source: CatalogueSource? = null,
    val editions: EditionChapterApi = unusedApi(),
    val signedIn: Boolean = false,
    val worker: CoroutineDispatcher,
    /** Where the site is read; the worker when null. */
    val io: CoroutineDispatcher? = null,
)

private fun page(vararg numbers: Int) = numbers.map { SChapter("/chapter/$it", "Chapter $it", it.toFloat()) }

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class NovelViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private suspend fun TestScope.fixture(setup: (PageSetup) -> PageSetup = { it }): NovelPageFixture {
        // Robolectric's class loader does not see the SQLite driver the JVM registered.
        Class.forName("org.sqlite.JDBC")

        val harness = ChapterSyncHarness(DatabaseFixture.open())

        // The writes the page leaves to the app's scope run as the test's own work, which it waits for.
        return NovelPageFixture(harness, this, backgroundScope, setup(PageSetup(worker = main.dispatcher)))
    }

    private fun TestScope.watch(model: NovelViewModel): List<NovelChapterList> {
        val lists = mutableListOf<NovelChapterList>()

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            model.uiState.map { it.list }.distinctUntilChanged().collect { lists += it }
        }

        return lists
    }

    @Test
    fun aNovelWithItsRowsDrawsThemInOneEmissionWithoutTheSite() = runTest {
        val page = fixture()
        val novel = page.harness.listedBefore(page.harness.fixture.novel())

        page.harness.fixture.chapters(novel.id, CHIKARI_CHAPTERS)

        val model = page.viewModel(novel.id)
        val lists = watch(model)

        advanceUntilIdle()

        // The screen's first state already holds every row: the list never shows empty, then full.
        assertEquals(listOf(CHIKARI_CHAPTERS), lists.map { it.chapters.size })
        assertEquals(novel.title, model.uiState.value.novel?.title)
        assertTrue(model.uiState.value.listLoaded)
    }

    @Test
    fun aNovelOpenedFromASourceTellsItsPageSoItsDescriptionOpensExpanded() = runTest {
        val page = fixture()
        val novel = page.harness.listedBefore(page.harness.fixture.novel())

        page.harness.fixture.chapters(novel.id, CHIKARI_CHAPTERS)

        val fromSource = page.viewModel(novel.id, fromSource = true)
        val fromLibrary = page.viewModel(novel.id)

        watch(fromSource)
        watch(fromLibrary)
        advanceUntilIdle()

        assertTrue(fromSource.uiState.value.fromSource)
        assertFalse(fromLibrary.uiState.value.fromSource)
    }

    @Test
    fun aPullToRefreshStartsASyncBesideTheSitesList() = runTest {
        val source = PagedSource(listOf(page(2, 1)))
        val page = fixture { it.copy(source = PagedCatalogue(source)) }
        val novel = page.harness.fixture.novel()
        val model = page.viewModel(novel.id)

        watch(model)
        advanceUntilIdle()
        model.onAction(NovelAction.Refresh)
        advanceUntilIdle()

        assertEquals(1, page.syncRequests)
    }

    @Test
    fun theSiteIsReadOnTheDispatcherOfTheSitesNotOnTheMainThread() = runTest {
        val site = StandardTestDispatcher(testScheduler, "site")
        val source = PagedSource(listOf(page(2, 1)))
        val page = fixture { it.copy(source = PagedCatalogue(source), io = site) }
        val novel = page.harness.fixture.novel()
        val readOn = mutableListOf<ContinuationInterceptor?>()

        source.beforePage = { readOn += currentCoroutineContext()[ContinuationInterceptor] }

        val model = page.viewModel(novel.id)

        watch(model)
        advanceUntilIdle()

        assertEquals(listOf<ContinuationInterceptor?>(site), readOn)
        assertEquals(2, model.uiState.value.list.chapters.size)
    }

    @Test
    fun anIncompleteListIsFetchedFromTheSiteEvenWithPulledRows() = runTest {
        val source = PagedSource(listOf(page(12, 11, 10, 9, 8, 7), page(6, 5, 4, 3, 2, 1)))
        val page = fixture { it.copy(source = PagedCatalogue(source)) }
        val novel = page.harness.fixture.novel()

        page.harness.fixture.chapters(novel.id, 10)

        val model = page.viewModel(novel.id)

        watch(model)
        advanceUntilIdle()

        assertNotNull(page.harness.novels.getNovelById(novel.id).chapterListCompleteAt)
        assertEquals(12, model.uiState.value.list.chapters.size)
    }

    @Test
    fun theServersListShowsAtOnceAndTheSiteConfirmsItWithoutMovingIt() = runTest {
        val shown = mutableListOf<Pair<Int, Boolean>>()
        val source = PagedSource(listOf(page(6, 5), page(4, 3), page(2, 1))).apply { pageMillis = PAGE_MILLIS }
        val page = fixture { it.copy(source = PagedCatalogue(source), editions = FakeEditions(1..6), signedIn = true) }
        val novel = page.harness.fixture.novel()

        page.links.setNovelIds(novel.id, serverNovelId = 7, serverEditionId = 70)

        val model = page.viewModel(novel.id)

        source.beforePage = { _ -> model.uiState.value.let { shown += it.list.chapters.size to it.refresh.turning } }
        watch(model)
        advanceUntilIdle()

        val confirmed = model.uiState.value.list.chapters

        // The count never moves page by page, and the indicator at the top turns meanwhile, as on Mihon's page
        assertEquals(1, shown.map { it.first }.distinct().size)
        assertTrue(shown.size == 3 && shown.all { it.second })
        assertTrue(confirmed.size == 6 && confirmed.none { it.provisional })
        assertFalse(model.uiState.value.refresh.turning)
    }

    @Test
    fun aRefreshOfAListedNovelKeepsItsRowsUntilTheSiteHasListedThemAll() = runTest {
        val pages = mutableListOf(page(2, 1))
        val longer = listOf(page(6, 5), page(4, 3), page(2, 1))
        val source = PagedSource(pages).apply { pageMillis = PAGE_MILLIS }
        val page = fixture { it.copy(source = PagedCatalogue(source)) }
        val novel = page.harness.fixture.novel()
        val model = page.viewModel(novel.id)
        val shown = mutableListOf<Int>()

        watch(model)
        advanceUntilIdle()
        pages.clear()
        pages += longer
        source.beforePage = { _ -> shown += model.uiState.value.list.chapters.size }
        model.onAction(NovelAction.Refresh)
        advanceUntilIdle()

        // As Mihon's page: a list already drawn changes once, at the end of the site's list
        assertEquals(listOf(2, 2, 2), shown)
        assertEquals(6, model.uiState.value.list.chapters.size)
    }

    @Test
    fun theHeartAndTheMarksAreOneWriteEach() = runTest {
        val page = fixture()
        val novel = page.harness.listedBefore(page.harness.fixture.novel(favorite = false))
        val chapters = page.harness.fixture.chapters(novel.id, MARKED_AT_ONCE)
        val model = page.viewModel(novel.id)
        val database = page.harness.fixture

        watch(model)
        advanceUntilIdle()

        val writes = buildList {
            listOf(NovelAction.Favorite, NovelAction.Swipe(chapters.first(), ChapterSwipe.ToggleRead),
                NovelAction.SelectAll(true), NovelAction.MarkSelectedRead(true), NovelAction.Favorite).forEach {
                val before = database.dirtySignals

                model.onAction(it)
                advanceUntilIdle()
                add(database.dirtySignals - before)
            }
        }

        assertEquals(listOf(1, 1, 0, 1, 1), writes)
        assertTrue(page.harness.chapters.getChaptersByNovelId(novel.id).all { it.read })
        assertFalse(page.harness.novels.getNovelById(novel.id).favorite)
    }

    @Test
    fun theHeartShowsInTheLibraryBeforeItsWriteIsDone() = runTest {
        val page = fixture()
        val novel = page.harness.listedBefore(page.harness.fixture.novel(favorite = false))
        val model = page.viewModel(novel.id)
        val writtenWhenShown = mutableListOf<Boolean>()

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            model.uiState.first { it.novel?.favorite == true }
            writtenWhenShown += page.harness.novels.getNovelById(novel.id).favorite
        }

        advanceUntilIdle()
        model.onAction(NovelAction.Favorite)
        advanceUntilIdle()

        assertEquals(listOf(false), writtenWhenShown)
        assertTrue(page.harness.novels.getNovelById(novel.id).favorite)
    }

    @Test
    fun aNovelOutsideTheLibraryIsDrawnOnceWithTheDefaultChapterSettings() = runTest {
        val page = fixture()
        val novel = page.harness.listedBefore(page.harness.fixture.novel(favorite = false))

        page.harness.fixture.chapters(novel.id, 10)
        page.harness.preferences.sortChapterByAscendingOrDescending.set(Novel.CHAPTER_SORT_ASC)

        val model = page.viewModel(novel.id)
        val lists = watch(model)

        advanceUntilIdle()

        assertEquals(1 to false, lists.size to model.uiState.value.novel?.sortDescending())
    }

    @Test
    fun aPagePreparedBeforeItsRouteOpensHasItsRowsInItsFirstState() = runTest {
        val page = fixture { it.copy(worker = StandardTestDispatcher(testScheduler)) }
        val novel = page.harness.listedBefore(page.harness.fixture.novel())

        page.harness.fixture.chapters(novel.id, CHIKARI_CHAPTERS)
        RoutePreparation.register(NovelRoute.preparer(this, { page.pages }, { page.marks }))
        RoutePreparation.start(NovelRoute(novel.id, fromSource = false))
        advanceUntilIdle()

        val first = page.viewModel(novel.id).uiState.value

        RoutePreparation.register(null)

        assertEquals(CHIKARI_CHAPTERS to novel.title, first.list.chapters.size to first.novel?.title)
    }

    @Test
    fun closingThePageWritesWhenItWasLastOpened() = runTest {
        val page = fixture()
        val novel = page.harness.listedBefore(page.harness.fixture.novel())
        val store = ViewModelStore()
        val factory = viewModelFactory { initializer { page.viewModel(novel.id) } }

        ViewModelProvider.create(store, factory)[NovelViewModel::class]
        advanceUntilIdle()
        store.clear()
        advanceUntilIdle()

        assertEquals(FLOW_START, page.harness.novels.getNovelById(novel.id).lastOpenedAt)
    }

    @Test
    fun aSwipeAndASelectionQueueTheirChaptersInTheDownloads() = runTest {
        val page = fixture()
        val novel = page.harness.listedBefore(page.harness.fixture.novel(sourceId = TEST_SOURCE_ID))
        val chapters = page.harness.fixture.chapters(novel.id, 3)
        val model = page.viewModel(novel.id)

        page.downloads.source.answer = { awaitCancellation() }
        watch(model)
        advanceUntilIdle()
        model.onAction(NovelAction.Swipe(chapters[0], ChapterSwipe.Download))
        advanceUntilIdle()
        model.onAction(NovelAction.SelectAll(true))
        model.onAction(NovelAction.DownloadSelected)
        advanceUntilIdle()

        val queued = page.downloads.manager.queueState.value.map { it.chapter.id }

        assertEquals(chapters[0].id, queued.first())
        assertEquals(chapters.map { it.id }.toSet(), queued.toSet())
        assertEquals(chapters.map { it.id }.toSet(), model.uiState.value.list.downloadStates.keys)
        assertTrue(model.uiState.value.selection.isEmpty())
    }

    @Test
    fun theRowsShowTheirDownloadsAndTheDownloadedOnlyModeKeepsThem() = runTest {
        val page = fixture()
        val novel = page.harness.listedBefore(page.harness.fixture.novel(sourceId = TEST_SOURCE_ID))
        val chapters = page.harness.fixture.chapters(novel.id, 3)

        page.downloads.writeOnDisk(novel, chapters[1])
        page.downloads.cache.invalidateCache()

        val model = page.viewModel(novel.id)

        watch(model)
        advanceUntilIdle()

        val states = model.uiState.value.list.items.filterIsInstance<ChapterListItem.Item>()
            .associate { it.chapter.id to it.downloadState }

        assertEquals(mapOf(chapters[0].id to null, chapters[1].id to Download.State.DOWNLOADED,
            chapters[2].id to null), states)

        page.downloadedOnly.value = true
        advanceUntilIdle()

        assertEquals(listOf(chapters[1].id), model.uiState.value.list.chapters.map { it.id })
        assertTrue(model.uiState.value.list.filtered)
    }

    @Test
    fun aDownloadMadeWhileThePageIsHiddenShowsOnItsReturn() = runTest {
        val page = fixture()
        val novel = page.harness.listedBefore(page.harness.fixture.novel(sourceId = TEST_SOURCE_ID))
        val chapters = page.harness.fixture.chapters(novel.id, 3)
        val model = page.viewModel(novel.id)

        // The page opens, then is left long enough for its gate to shut
        advanceUntilIdle()
        page.downloads.writeOnDisk(novel, chapters[1])
        page.downloads.cache.invalidateCache()
        // The downloads run in the background scope, which advanceUntilIdle leaves alone
        runCurrent()

        val lists = watch(model)

        advanceUntilIdle()

        val states = lists.last().items.filterIsInstance<ChapterListItem.Item>()
            .associate { it.chapter.id to it.downloadState }

        assertEquals(mapOf(chapters[0].id to null, chapters[1].id to Download.State.DOWNLOADED,
            chapters[2].id to null), states)
    }

    @Test
    fun theMenuOfTheBarDownloadsTheNextUnreadChaptersInReadingOrder() = runTest {
        val page = fixture()
        val novel = page.harness.listedBefore(page.harness.fixture.novel(sourceId = TEST_SOURCE_ID))
        // In reading order: the site lists the newest first.
        val chapters = page.harness.fixture.chapters(novel.id, 4).sortedByDescending { it.sourceOrder }
        val model = page.viewModel(novel.id)

        page.downloads.source.answer = { awaitCancellation() }
        page.harness.chapters.setRead(listOf(chapters[0].id), read = true)
        watch(model)
        advanceUntilIdle()
        model.onAction(NovelAction.DownloadNext(DownloadAmount.CUSTOM, custom = 2))
        advanceUntilIdle()

        assertEquals(listOf(chapters[1].id, chapters[2].id),
            page.downloads.manager.queueState.value.map { it.chapter.id })
    }

    @Test
    fun aNovelLeavingTheLibraryLosesItsCoverAndItsDownloadsWhenTheMemberSaysSo() = runTest {
        val page = fixture()
        val novels = page.harness.novels
        val stored = novels.insertNetworkNovel(listOf(networkNovel(sourceId = TEST_SOURCE_ID)
            .copy(thumbnailUrl = "https://example.org/cover.jpg"))).single()

        novels.update(NovelUpdate(stored.id) { favoriteAt = FAVORITE_TIME })

        val novel = page.harness.listedBefore(novels.getNovelById(stored.id))
        val chapters = page.harness.fixture.chapters(novel.id, 2)
        val cover = checkNotNull(page.covers.getCoverFile(novel.thumbnailUrl)).apply {
            parentFile?.mkdirs()
            writeText("cover")
        }

        val file = page.downloads.writeOnDisk(novel, chapters[0])

        page.downloads.cache.invalidateCache()

        val model = page.viewModel(novel.id)

        watch(model)
        advanceUntilIdle()
        model.onAction(NovelAction.Favorite)
        advanceUntilIdle()

        val question = model.uiState.value.notices.last()

        assertFalse(cover.exists())
        assertEquals(2, model.uiState.value.notices.size)

        model.onAction(NovelAction.NoticeDone(question.id, NrNoticeResult.Performed))
        advanceUntilIdle()

        assertFalse(file.exists())
    }
}
