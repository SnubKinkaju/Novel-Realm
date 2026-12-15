package com.novelrealm.mobile.feature.novel.source

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.model.AddLibraryEntryRequest
import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.reading.ChapterActivity
import com.novelrealm.mobile.core.data.reading.ChapterGestureStore
import com.novelrealm.mobile.core.data.sheetreport.SheetFirstUseFixture
import com.novelrealm.mobile.core.data.sheetreport.SheetFixtureContext
import com.novelrealm.mobile.core.data.source.ExtensionsFixture
import com.novelrealm.mobile.core.data.source.RECORDED_READ
import com.novelrealm.mobile.core.data.source.RECORDED_SLUG
import com.novelrealm.mobile.core.data.source.TestSite
import com.novelrealm.mobile.core.data.source.browse.SourceBrowseRepository
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.data.source.preference.SourcePreferencesStore
import com.novelrealm.mobile.core.data.source.sheet.SourceNovelRepository
import com.novelrealm.mobile.core.data.sitetext.chikariFirstChapter
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.novel.detail.NovelPageRequest
import com.novelrealm.mobile.feature.novel.download.DownloadAmount
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.HttpException
import retrofit2.Response

private const val URL = "/novels/$RECORDED_SLUG"
private const val HTTP_UNPROCESSABLE = 422

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class SourceNovelViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val preferences = SourcePreferencesStore(InMemorySharedPreferences(), deviceLanguage = "en")

    private lateinit var server: SheetFirstUseFixture

    private lateinit var extensions: ExtensionsFixture

    private suspend fun TestScope.viewModel(url: String = URL, setup: SheetFirstUseFixture.() -> Unit = {}):
        SourceNovelViewModel {
        val dispatcher = StandardTestDispatcher(testScheduler)

        extensions = ExtensionsFixture(listOf(TestSite("alpha", "Alpha")), folder.root, dispatcher)

        val registry = extensions.registry(preferences.addedExtensions, backgroundScope)
        val repository = SourceNovelRepository(SourceBrowseRepository(registry, extensions.index, preferences,
            dispatcher), registry, dispatcher, backgroundScope)
        val context = SheetFixtureContext(File(folder.root, "sheets"), backgroundScope, dispatcher)

        server = SheetFirstUseFixture(context) { registry.siteOf(it)?.key }.apply(setup)
        extensions.index.load()
        preferences.setExtensionAdded("alpha", added = true)
        runCurrent()

        val route = mapOf("sourceId" to registry.sources.value.keys.single(), "url" to url, "title" to "Listed")

        return SourceNovelViewModel(repository, server.firstUse, ChapterGestureStore(InMemorySharedPreferences()),
            SavedStateHandle(route))
    }

    @Test
    fun theListedTitleShowsUntilTheSiteGivesTheDetailsAndTheChapters() = runTest {
        val model = viewModel()
        val listed = model.uiState.value.novel
        val state = model.loaded()

        assertEquals(SNovel(URL, "Listed"), listed)
        assertEquals("I Shall Seal the Heavens", state.novel.title)
        assertEquals(URL, state.novel.url)
        assertEquals(3, state.chapters.size)
        assertEquals("Alpha", state.sourceName)
        assertEquals("https://alpha.example.org$URL", state.webUrl)
        assertFalse(state.detailsLoading || state.chaptersLoading)
    }

    @Test
    fun aNovelTheSiteLostSaysWhyInPlaceAndIsNeverReportedEmpty() = runTest {
        val model = viewModel(url = "/novels/lost")
        val state = model.loaded()

        assertTrue(state.detailsError != null)
        assertTrue(state.chaptersError != null)
        assertFalse(state.reportable)

        model.onAction(SourceNovelAction.AddToLibrary)
        model.onAction(SourceNovelAction.Rate)
        runCurrent()

        assertEquals(emptyList<Any>(), model.uiState.value.notices)
        assertTrue(server.sheets.reports.isEmpty())
    }

    @Test
    fun aNovelTheServerKnowsGivesItsPlaceAtOnceWithoutAReport() = runTest {
        val model = viewModel { sheets.onLookup = { listOf(sheets.known("alpha", URL)) } }

        val handover = model.handedOver()

        assertEquals(SourceNovelHandover(12), handover)
        assertTrue(server.sheets.reports.isEmpty())
        assertEquals(URL, server.sheets.lookups.single().propertyEntries.single().address)
    }

    @Test
    fun openingAChapterReportsTheNovelThenOpensThatChapterOnTheServer() = runTest {
        val model = viewModel()
        val oldest = model.loaded().chapters.last()

        model.onAction(SourceNovelAction.OpenChapter(oldest.url))

        assertEquals(SourceNovelHandover(12, chapterId = 100), model.handedOver())
        assertEquals(listOf("alpha"), server.sheets.reports.map { it.source })
        assertEquals(3, server.sheets.reports.single().chapters.size)
    }

    @Test
    fun aChapterTappedIsReadOnItsSiteBesideTheReportAndOpensWithoutAnotherCallToTheServer() = runTest {
        val answer = CompletableDeferred<Unit>()
        val model = viewModel { sheets.onReport = { request -> answer.await().let { sheets.answer(request) } } }
        val oldest = model.loaded().chapters.last()

        model.onAction(SourceNovelAction.OpenChapter(oldest.url))
        runCurrent()

        assertNull(model.uiState.value.handover)

        answer.complete(Unit)

        assertEquals(SourceNovelHandover(12, chapterId = 100), model.handedOver())

        val opened = server.chapterRepository.getChapter(12, 100) as ApiResult.Success

        assertEquals(chikariFirstChapter(), opened.data.content)
        assertEquals(30L, opened.data.editionId)
        assertEquals(1, opened.data.chapterNumber)
        assertEquals(1, extensions.site.paths.count { it == RECORDED_READ })
        assertEquals(emptyList<String>(), server.pageCalls)
    }

    @Test
    fun theMemberHasNoMarksOnANovelTheReportCreatedSoTheReaderAsksForNone() = runTest {
        val model = viewModel()
        val oldest = model.loaded().chapters.last()

        model.onAction(SourceNovelAction.OpenChapter(oldest.url))
        model.handedOver()

        assertEquals(ChapterActivity(emptyMap(), emptySet()), server.marks.recent(12))
        assertEquals(emptyList<String>(), server.pageCalls)
    }

    @Test
    fun aChapterTappedBeforeTheSiteAnsweredOpensOnceItHas() = runTest {
        val model = viewModel()

        model.onAction(SourceNovelAction.OpenChapter("$URL/1"))

        assertTrue(model.uiState.value.reporting)
        assertEquals(SourceNovelHandover(12, chapterId = 100), model.handedOver())
        assertEquals(1, server.sheets.reports.size)
    }

    @Test
    fun aSecondTapWhileTheFirstWaitsOpensTheLastChapterTapped() = runTest {
        val answer = CompletableDeferred<Unit>()
        val model = viewModel { sheets.onReport = { request -> answer.await().let { sheets.answer(request) } } }
        val chapters = model.loaded().chapters

        model.onAction(SourceNovelAction.OpenChapter(chapters.last().url))
        runCurrent()
        model.onAction(SourceNovelAction.OpenChapter(chapters.first().url))
        answer.complete(Unit)

        assertEquals(SourceNovelHandover(12, chapterId = 102), model.handedOver())
        assertEquals(1, server.sheets.reports.size)
    }

    @Test
    fun theLibraryAddedFromThePageOpensThePageOfTheServersNovelDrawn() = runTest {
        val model = viewModel()

        model.loaded()
        model.onAction(SourceNovelAction.AddToLibrary)
        model.handedOver()

        assertTrue("GET /api/novels/12" in server.pageCalls)
        assertTrue("GET /api/chapters/novel/12" in server.pageCalls)
    }

    @Test
    fun aChapterTheServerGivesNoIdOfOpensOnItsSiteOverThePageOfTheServersNovel() = runTest {
        val model = viewModel { sheets.onReport = { request -> sheets.answer(request).copy(chapters = emptyList()) } }
        val oldest = model.loaded().chapters.last()

        model.onAction(SourceNovelAction.OpenChapter(oldest.url))

        val onSite = SitePage("https://alpha.example.org${oldest.url}", oldest.name)

        assertEquals(SourceNovelHandover(12, sitePage = onSite), model.handedOver())
    }

    @Test
    fun aChapterNoReportReachesOpensOnItsSiteOverThisPage() = runTest {
        val model = viewModel { sheets.onReport = { throw IOException("offline") } }
        val oldest = model.loaded().chapters.last()

        model.onAction(SourceNovelAction.OpenChapter(oldest.url))

        val state = model.uiState.first { it.sitePage != null }

        assertEquals(SitePage("https://alpha.example.org${oldest.url}", oldest.name), state.sitePage)
        assertNull(state.handover)

        model.onAction(SourceNovelAction.SitePageOpened)

        assertNull(model.uiState.value.sitePage)
    }

    @Test
    fun ratingTheNovelReportsItThenOpensTheEditorOfTheReview() = runTest {
        val model = viewModel()

        model.loaded()
        model.onAction(SourceNovelAction.Rate)

        assertEquals(SourceNovelHandover(12, rate = true), model.handedOver())
        assertEquals(1, server.sheets.reports.size)
    }

    @Test
    fun theDownloadOfTheBarReportsTheNovelThenAsksItOfTheServersPage() = runTest {
        val model = viewModel()
        val asked = NovelPageRequest(download = DownloadAmount.CUSTOM, count = 3)

        model.loaded()

        model.onAction(SourceNovelAction.AskServerPage(asked))

        assertEquals(SourceNovelHandover(12, request = asked), model.handedOver())
        assertEquals(1, server.sheets.reports.size)
    }

    @Test
    fun theFilterOfTheBarOpensTheServersPageOnItsSheet() = runTest {
        val model = viewModel()

        model.loaded()
        model.onAction(SourceNovelAction.AskServerPage(NovelPageRequest(filters = true)))

        assertEquals(SourceNovelHandover(12, request = NovelPageRequest(filters = true)), model.handedOver())
    }

    @Test
    fun aReportTheServerCannotReachWaitsOnThePhoneAndSaysSo() = runTest {
        val model = viewModel { sheets.onReport = { throw IOException("offline") } }

        model.loaded()
        model.onAction(SourceNovelAction.Rate)

        val state = model.uiState.first { !it.reporting && it.notices.isNotEmpty() }

        assertEquals(UiText.Resource(R.string.common_report_waiting_message), state.notices.single().message)
        assertNull(state.handover)
        assertEquals(1, server.pending.sheets(SheetFirstUseFixture.ACCOUNT).size)
    }

    @Test
    fun aReportTheServerRefusesIsNotKeptAndTheNovelStaysOnItsSite() = runTest {
        val model = viewModel {
            sheets.onReport = { throw HttpException(Response.error<Any>(HTTP_UNPROCESSABLE, "".toResponseBody())) }
        }

        model.loaded()
        model.onAction(SourceNovelAction.Rate)

        val state = model.uiState.first { !it.reporting && it.notices.isNotEmpty() }

        assertNull(state.handover)
        assertNull(state.sitePage)
        assertTrue(server.pending.sheets(SheetFirstUseFixture.ACCOUNT).isEmpty())
    }

    @Test
    fun theLibraryButtonReportsTheNovelThenAddsItWithTheEditionOfTheSite() = runTest {
        val model = viewModel()

        model.loaded()
        model.onAction(SourceNovelAction.AddToLibrary)

        assertEquals(SourceNovelHandover(12), model.handedOver())
        assertEquals(listOf(AddLibraryEntryRequest(12, 30, null)), server.added)
        assertTrue(server.filed.isEmpty())
    }

    @Test
    fun aMemberAskedForAShelfChoosesItBeforeTheNovelIsReported() = runTest {
        val model = viewModel { library.destination = ShelfPreferenceResponse(null, ShelfDestinationType.ASK) }

        model.loaded()
        model.onAction(SourceNovelAction.AddToLibrary)

        val choices = model.uiState.first { it.shelfChoices != null }.shelfChoices

        assertEquals(listOf(3L, 7L), choices?.shelves?.map { it.id })
        assertTrue(server.sheets.reports.isEmpty())

        model.onAction(SourceNovelAction.ChooseShelves(listOf(7L)))

        assertEquals(SourceNovelHandover(12), model.handedOver())
        assertEquals(listOf(7L), server.filed.single().placement?.categoryIds)
    }

    @Test
    fun aSwipedChapterIsMarkedReadOnTheServerOnceTheNovelIsReported() = runTest {
        val marked = mutableListOf<Long>()
        val model = viewModel { reading.onRead = { request -> request.enabledIds.also { marked += it } } }
        val newest = model.loaded().chapters.first()

        model.onAction(SourceNovelAction.MarkChapter(newest.url, bookmark = false))

        assertEquals(SourceNovelHandover(12), model.handedOver())
        assertEquals(listOf(102L), marked)
    }
}

/** The state once the site answered, on the threads of OkHttp. */
private suspend fun SourceNovelViewModel.loaded() = uiState.first { !it.detailsLoading && !it.chaptersLoading }

/** The page of the server's novel that takes this page's place. */
private suspend fun SourceNovelViewModel.handedOver() = uiState.first { it.handover != null }.handover
