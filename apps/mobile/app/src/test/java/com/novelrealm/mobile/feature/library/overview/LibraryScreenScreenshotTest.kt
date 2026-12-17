package com.novelrealm.mobile.feature.library.overview

import androidx.compose.ui.test.hasText
import com.novelrealm.mobile.core.data.libraryupdate.work.StartLibraryUpdate
import com.novelrealm.mobile.core.data.category.NewCategory
import com.novelrealm.mobile.core.data.chapter.ChapterRepository
import com.novelrealm.mobile.core.data.library.LibraryTestbed
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.chapters
import com.novelrealm.mobile.core.database.novel
import com.novelrealm.mobile.core.preference.library.LibraryDisplayMode
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val TITLES = listOf("Brumes et Lanternes", "La Cité des Marées", "Lumière Nocturne", "Aube Fantastique",
    "Le Dernier Phare", "Sous les Saules")

/** Mihon's library: a grid of covers with their unread counts, its categories as tabs, its list, and empty. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class LibraryScreenScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()
    @get:Rule val folder = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()

    private val navigation = LibraryNavigation({}, {}, {}, {}, {})

    private fun library(seed: suspend LibraryTestbed.() -> Unit = {}): LibraryViewModel {
        val testbed = runBlocking {
            LibraryTestbed(DatabaseFixture.open(), folder.root, dispatcher, CoroutineScope(dispatcher)).apply { seed() }
        }

        val viewModel = LibraryViewModel(testbed.component.shelfRepository, testbed.libraryPreferences,
            testbed.basePreferences, StartLibraryUpdate { true })

        screenshots.provide(LibraryViewModel::class.java, viewModel)

        return viewModel
    }

    private suspend fun LibraryTestbed.novels() = TITLES.mapIndexed { index, title ->
        val novel = fixture.novel(title)
        val chapters = fixture.chapters(novel.id, 12)

        ChapterRepository(fixture.handler).setRead(chapters.take(index * 2).map { it.id }, read = true)
        novel
    }

    private fun shows(text: String) = {
        screenshots.compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun theGridShowsTheCoversWithTheirUnreadCounts() {
        library { novels() }

        screenshots.capture("library-grid", shows(TITLES.first())) { LibraryScreen(navigation) }
    }

    @Test
    fun theCategoriesAreTabsWithTheirCounts() {
        library {
            val novels = novels()

            categoryRepository.insertAll(listOf(NewCategory("Été", 0), NewCategory("Hiver", 0)))

            val (summer, winter) = categories().let { it.getValue("Été") to it.getValue("Hiver") }

            novels.take(4).forEach { novelCategoryRepository.setNovelCategories(it.id, listOf(summer.id)) }
            novels.drop(4).forEach { novelCategoryRepository.setNovelCategories(it.id, listOf(winter.id)) }
            libraryPreferences.categoryNumberOfItems.set(true)
        }

        screenshots.capture("library-categories", shows("Hiver")) { LibraryScreen(navigation) }
    }

    @Test
    fun theListShowsEachNovelOnARowWithItsResumeButton() {
        library {
            novels()
            libraryPreferences.displayMode.set(LibraryDisplayMode.List)
            libraryPreferences.showContinueReadingButton.set(true)
        }

        screenshots.capture("library-list", shows(TITLES.last())) { LibraryScreen(navigation) }
    }

    @Test
    fun anEmptyLibrarySaysSo() {
        val viewModel = library()

        screenshots.capture("library-empty", { !viewModel.uiState.value.isLoading }) { LibraryScreen(navigation) }

        assertTrue(viewModel.uiState.value.isLibraryEmpty)
    }
}
