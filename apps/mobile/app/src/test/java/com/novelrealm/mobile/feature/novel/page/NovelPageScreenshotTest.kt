package com.novelrealm.mobile.feature.novel.page

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.database.networkChapter
import com.novelrealm.mobile.core.database.networkNovel
import com.novelrealm.mobile.feature.novel.chapters.ChapterListPhase
import com.novelrealm.mobile.feature.novel.chapters.chapterListOf
import com.novelrealm.mobile.feature.novel.header.NovelSiteLine
import com.novelrealm.mobile.feature.novel.overview.NovelNavigation
import com.novelrealm.mobile.feature.novel.overview.NovelUiState
import com.novelrealm.mobile.feature.novel.opening.ListingHold
import com.novelrealm.mobile.feature.novel.refresh.RefreshStatus
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val NOVEL_ID = 23L
private const val CHAPTERS = 40
private const val READ = 3
private const val TABLET = "fr-rFR-sw800dp-w1280dp-h800dp-xlarge-long-notround-land-notnight-mdpi-keyshidden-nonav"

private val SITE = NovelSiteLine(sourceId = 1, name = "Royal Road", stub = false, webUrl = "https://example.com/n/23")

private val DETAILED: Novel = networkNovel("Le Chant des Marées").copy(
    id = NOVEL_ID,
    author = "Iris Valmont",
    description = "Une cartographe suit les marées jusqu'aux îles que les cartes ont oubliées.",
    genre = listOf("Fantasy", "Aventure", "Mystère"),
    status = SNovel.Status.ONGOING.ordinal.toLong(),
    initialized = true,
)

private fun rows(novel: Novel): List<Chapter> = (CHAPTERS downTo 1).map { index ->
    networkChapter(novel.id, index).copy(id = index.toLong(), sourceOrder = (CHAPTERS - index).toLong(),
        read = index <= READ)
}

private fun shown(novel: Novel, chapters: List<Chapter> = rows(novel), site: NovelSiteLine = SITE) = NovelUiState(
    novel = novel,
    site = site,
    list = chapterListOf(novel, chapters, hideMissing = false),
    listLoaded = true,
)

/**
 * The page of a novel in the states it opens in: drawn from its row, before its details, listing, failed, stubbed;
 * its description collapsed on a phone and open on a tablet.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class NovelPageScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()

    private fun capture(name: String, state: NovelUiState) = screenshots.capture(name) {
        NovelPage(NovelPageInput(state, {}, NovelNavigation({})))
    }

    @Test
    fun aDetailedNovelShowsItsHeaderAndItsChaptersAtOnce() = capture("novel-page", shown(DETAILED))

    @Test
    fun aNovelWithoutItsDetailsShowsItsTitleAndItsRows() =
        capture("novel-page-uninitialized", shown(networkNovel("Le Chant des Marées").copy(id = NOVEL_ID)))

    @Test
    fun anEmptyListBeingListedTurnsTheIndicatorAtTheTop() {
        val listing = RefreshStatus(ChapterListPhase.LISTING, hold = ListingHold.Growing)

        capture("novel-page-listing", shown(DETAILED, emptyList()).copy(refresh = listing))
    }

    @Test
    fun aSiteThatFailedOffersToTryAgain() = capture("novel-page-site-error",
        shown(DETAILED, emptyList()).copy(refresh = RefreshStatus(ChapterListPhase.FAILED)))

    @Test
    fun aNovelOfAMissingSiteWarnsItCannotBeRefreshed() =
        capture("novel-page-stub", shown(DETAILED, site = SITE.copy(name = "Lumière Nocturne", stub = true)))

    @Test
    @Config(qualifiers = TABLET)
    fun aTabletShowsTheHeaderBesideTheChapters() = capture("novel-page-tablet", shown(DETAILED))

    @Test
    fun aPhoneOpensTheDescriptionCollapsedWhereverThePageWasOpenedFrom() {
        screenshots.show { NovelPage(NovelPageInput(shown(DETAILED), {}, NovelNavigation({}))) }

        screenshots.compose.onNodeWithContentDescription("Développer la description").assertExists()
    }

    @Test
    fun theNotesShowTheirMarkdownRatherThanItsMarks() {
        val noted = DETAILED.copy(notes = "**Relire** le chapitre 3")

        screenshots.show { NovelPage(NovelPageInput(shown(noted), {}, NovelNavigation({}))) }

        screenshots.compose.onNodeWithText("Relire le chapitre 3").assertExists()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun aTabletOpensTheDescriptionExpanded() {
        screenshots.show { NovelPage(NovelPageInput(shown(DETAILED), {}, NovelNavigation({}))) }

        screenshots.compose.onNodeWithContentDescription("Réduire la description").assertExists()
    }
}
