package com.novelrealm.mobile.feature.library.overview

import com.novelrealm.mobile.core.data.category.NewCategory
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.download.TEST_SOURCE_ID
import com.novelrealm.mobile.core.data.library.LibraryTestbed
import com.novelrealm.mobile.core.data.novel.NovelUpdate
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.FAVORITE_TIME
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.networkNovel
import com.novelrealm.mobile.core.database.novel
import com.novelrealm.mobile.core.preference.checkbox.CheckboxChoice
import com.novelrealm.mobile.feature.library.notice.LibraryNotice
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val LIBRARY_QUERY = "FROM libraryView"

class LibraryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private suspend fun TestScope.testbed(): LibraryTestbed =
        LibraryTestbed(DatabaseFixture.open(), folder.root, mainDispatcherRule.dispatcher, backgroundScope)

    private fun LibraryTestbed.viewModel() =
        LibraryViewModel(component.shelfRepository, libraryPreferences, basePreferences)

    private fun TestScope.shown(viewModel: LibraryViewModel): Job =
        backgroundScope.launch { viewModel.uiState.collect {} }.also { runCurrent() }

    private fun LibraryUiState.titles(page: String) =
        getItemsForCategory(displayedCategories.first { it.name == page }).map { it.libraryNovel.novel.title }

    @Test
    fun theLibraryShowsEachCategoryWithItsNovelsAndTheirUnreadCounts() = runTest {
        val testbed = testbed()
        val fixture = testbed.fixture
        val river = fixture.novel("River")
        val sea = fixture.novel("Sea")

        ChapterRepository(fixture.handler).setRead(fixture.chapters(river.id, 5).take(2).map { it.id }, read = true)
        testbed.categoryRepository.insert(NewCategory("Summer", 0))
        testbed.novelCategoryRepository.setNovelCategories(sea.id, listOf(testbed.categories().getValue("Summer").id))

        val viewModel = testbed.viewModel()
        shown(viewModel)

        val state = viewModel.uiState.value

        assertEquals(listOf("", "Summer"), state.displayedCategories.map { it.name })
        assertEquals(listOf("River"), state.titles(""))
        assertEquals(listOf("Sea"), state.titles("Summer"))
        assertEquals(3L, state.getItemsForCategory(state.displayedCategories.first()).single().unreadCount)
    }

    @Test
    fun theLibraryIsNotQueriedWhileHiddenAndOnceWhenShownAgain() = runTest {
        val testbed = testbed()
        val fixture = testbed.fixture
        val chapters = fixture.chapters(fixture.novel().id, 60)
        val reads = ChapterRepository(fixture.handler)
        val viewModel = testbed.viewModel()
        val tab = shown(viewModel)

        val shownQueries = fixture.driver.queriesOf(LIBRARY_QUERY)

        tab.cancel()
        advanceTimeBy(6_000)
        runCurrent()

        // A minute of reading: a chapter finished every second, each a write the library observes
        chapters.forEach { chapter ->
            reads.setRead(listOf(chapter.id), read = true)
            advanceTimeBy(1_000)
        }

        assertEquals(shownQueries, fixture.driver.queriesOf(LIBRARY_QUERY))

        shown(viewModel)

        assertEquals(shownQueries + 1, fixture.driver.queriesOf(LIBRARY_QUERY))
        assertEquals(0L, viewModel.uiState.value.libraryData.favorites.single().unreadCount)
    }

    @Test
    fun aRemovalTakesTheNovelsOutAtOnceAndUndoPutsThemBackAsTheyWere() = runTest {
        val testbed = testbed()
        val river = testbed.fixture.novel("River")
        val viewModel = testbed.viewModel()
        shown(viewModel)

        viewModel.onAction(LibraryAction.ToggleSelection(0, river.id))
        viewModel.onAction(LibraryAction.RemoveSelection)
        runCurrent()

        val removed = viewModel.uiState.value.notices.single() as LibraryNotice.Removed

        assertEquals(1, removed.count)
        assertTrue(viewModel.uiState.value.isLibraryEmpty)
        assertTrue(viewModel.uiState.value.selection.isEmpty())

        viewModel.onAction(LibraryAction.NoticeEnded(removed.id, performed = true))
        runCurrent()

        assertEquals(FAVORITE_TIME, testbed.novelRepository.getNovelById(river.id).favoriteAt)
        assertEquals(listOf(river.id), viewModel.uiState.value.libraryData.favorites.map { it.id })
        assertEquals(emptyList<LibraryNotice>(), viewModel.uiState.value.notices)
    }

    @Test
    fun theSelectionMovesBetweenCategoriesKeepingTheOthers() = runTest {
        val testbed = testbed()
        val river = testbed.fixture.novel("River")

        testbed.categoryRepository.insertAll(listOf(NewCategory("Summer", 0), NewCategory("Winter", 0)))

        val (summer, winter) = testbed.categories().let { it.getValue("Summer") to it.getValue("Winter") }

        testbed.novelCategoryRepository.setNovelCategories(river.id, listOf(summer.id))

        val viewModel = testbed.viewModel()
        shown(viewModel)

        viewModel.onAction(LibraryAction.ToggleSelection(summer.id, river.id))
        viewModel.onAction(LibraryAction.OpenChangeCategory)

        val dialog = viewModel.uiState.value.dialog as LibraryDialog.ChangeCategory

        assertEquals(listOf(river.id), dialog.novelIds)
        assertEquals(listOf(true, false), dialog.initialSelection.map { it is CheckboxChoice.State.Checked })

        viewModel.onAction(LibraryAction.SetCategories(dialog.novelIds, listOf(winter.id), emptyList()))
        runCurrent()

        assertEquals(listOf("River"), viewModel.uiState.value.titles("Winter"))
        assertEquals(listOf("River"), viewModel.uiState.value.titles("Summer"))
        assertNull(viewModel.uiState.value.dialog)
    }

    @Test
    fun aMoveConfirmedOnceTheDialogClosedStillMovesTheNovels() = runTest {
        val testbed = testbed()
        val river = testbed.fixture.novel("River")

        testbed.categoryRepository.insertAll(listOf(NewCategory("Summer", 0), NewCategory("Winter", 0)))

        val (summer, winter) = testbed.categories().let { it.getValue("Summer") to it.getValue("Winter") }

        testbed.novelCategoryRepository.setNovelCategories(river.id, listOf(summer.id))

        val viewModel = testbed.viewModel()
        shown(viewModel)

        viewModel.onAction(LibraryAction.ToggleSelection(summer.id, river.id))
        viewModel.onAction(LibraryAction.OpenChangeCategory)

        val dialog = viewModel.uiState.value.dialog as LibraryDialog.ChangeCategory

        // The dialog closes itself, then confirms.
        viewModel.onAction(LibraryAction.CloseDialog)
        viewModel.onAction(LibraryAction.SetCategories(dialog.novelIds, listOf(winter.id), listOf(summer.id)))
        runCurrent()

        val categories = testbed.novelCategoryRepository.getCategoriesByNovelId(river.id).map { it.name }

        assertEquals(listOf("Winter"), categories)
        assertEquals(listOf("River"), viewModel.uiState.value.titles("Winter"))
    }

    @Test
    fun theResumeButtonOpensTheNextUnreadChapterOrSaysThereIsNone() = runTest {
        val testbed = testbed()
        val fixture = testbed.fixture
        val river = fixture.novel("River")
        val chapters = fixture.chapters(river.id, 3)
        val viewModel = testbed.viewModel()
        shown(viewModel)

        ChapterRepository(fixture.handler).setRead(listOf(chapters[0].id, chapters[2].id), read = true)
        viewModel.onAction(LibraryAction.ContinueReading(river.id))
        runCurrent()

        assertEquals(chapters[1].id, viewModel.uiState.value.chapterToOpen)

        viewModel.onAction(LibraryAction.ChapterOpened)
        viewModel.onAction(LibraryAction.ToggleSelection(0, river.id))
        viewModel.onAction(LibraryAction.MarkRead(read = true))
        runCurrent()
        viewModel.onAction(LibraryAction.ContinueReading(river.id))
        runCurrent()

        assertNull(viewModel.uiState.value.chapterToOpen)
        assertTrue(viewModel.uiState.value.notices.single() is LibraryNotice.NoNextChapter)
    }

    @Test
    fun theSearchKeepsTheNovelsItMatchesOnceTheTypingPauses() = runTest {
        val testbed = testbed()

        testbed.fixture.novel("River")
        testbed.fixture.novel("Sea")

        val viewModel = testbed.viewModel()
        shown(viewModel)

        viewModel.onAction(LibraryAction.Search("riv"))
        runCurrent()

        assertEquals(2, viewModel.uiState.value.libraryData.favorites.size)

        advanceTimeBy(300)
        runCurrent()

        assertEquals(listOf("River"), viewModel.uiState.value.libraryData.favorites.map { it.libraryNovel.novel.title })
    }

    @Test
    fun theDownloadedOnlyModeKeepsTheNovelsWithDownloadedChaptersAndCountsThem() = runTest {
        val testbed = testbed()
        val fixture = testbed.fixture
        val river = fixture.novel("River", TEST_SOURCE_ID)
        val sea = fixture.novel("Sea", TEST_SOURCE_ID)

        fixture.chapters(sea.id, 2)
        fixture.chapters(river.id, 3).take(2).forEach { testbed.downloads.writeOnDisk(river, it) }
        testbed.basePreferences.downloadedOnly.set(true)
        testbed.libraryPreferences.downloadBadge.set(true)

        val viewModel = testbed.viewModel()
        shown(viewModel)
        runCurrent()

        val favorites = viewModel.uiState.value.libraryData.favorites

        assertEquals(listOf("River"), favorites.map { it.libraryNovel.novel.title })
        assertEquals(2, favorites.single().badges.downloadCount)
    }

    @Test
    fun aRemovalDeletesTheCoversAndAsksBeforeDeletingTheDownloads() = runTest {
        val testbed = testbed()
        val novels = testbed.novelRepository
        val stored = novels.insertNetworkNovel(listOf(networkNovel("River", TEST_SOURCE_ID)
            .copy(thumbnailUrl = "https://example.org/river.jpg"))).single()

        novels.update(NovelUpdate(stored.id) { favoriteAt = FAVORITE_TIME })

        val river = novels.getNovelById(stored.id)
        val cover = checkNotNull(testbed.coverCache.getCoverFile(river.thumbnailUrl)).apply {
            parentFile?.mkdirs()
            writeText("cover")
        }

        val file = testbed.downloads.writeOnDisk(river, testbed.fixture.chapters(river.id, 1).single())
        val viewModel = testbed.viewModel()
        shown(viewModel)
        runCurrent()

        viewModel.onAction(LibraryAction.ToggleSelection(0, river.id))
        viewModel.onAction(LibraryAction.RemoveSelection)
        runCurrent()

        val question = viewModel.uiState.value.notices.filterIsInstance<LibraryNotice.DeleteDownloads>().single()

        assertFalse(cover.exists())
        assertTrue(file.exists())

        viewModel.onAction(LibraryAction.NoticeEnded(question.id, performed = true))
        runCurrent()

        assertFalse(file.exists())
    }

    @Test
    fun closingANovelPageDoesNotSendTheLibraryAgain() = runTest {
        val testbed = testbed()
        val river = testbed.fixture.novel("River")
        val viewModel = testbed.viewModel()
        val states = mutableListOf<LibraryUiState>()

        backgroundScope.launch { viewModel.uiState.collect { states += it } }
        runCurrent()

        val shownStates = states.size

        testbed.novelRepository.update(NovelUpdate(river.id) { lastOpenedAt = FAVORITE_TIME })
        runCurrent()

        assertEquals(shownStates, states.size)
    }

    @Test
    fun aNewLibraryReadsFromAToZ() = runTest {
        val testbed = testbed()

        listOf("Bravo", "Alpha", "Charlie").forEach { testbed.fixture.novel(it) }

        val viewModel = testbed.viewModel()
        shown(viewModel)

        assertEquals(listOf("Alpha", "Bravo", "Charlie"), viewModel.uiState.value.titles(""))
    }
}
