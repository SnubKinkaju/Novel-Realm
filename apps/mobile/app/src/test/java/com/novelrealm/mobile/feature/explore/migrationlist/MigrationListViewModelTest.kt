package com.novelrealm.mobile.feature.explore.migrationlist

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.model.ChapterPairRequest
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.LibraryEditionMoveRequest
import com.novelrealm.client.model.LibraryReadingResponse
import com.novelrealm.client.model.ReadChapterResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.migration.MigrationTestbed
import com.novelrealm.mobile.core.data.migration.REPORTED
import com.novelrealm.mobile.core.data.migration.libraryEdition
import com.novelrealm.mobile.core.data.migration.search.MigrationPick
import com.novelrealm.mobile.core.data.migration.settings.MigrationSearchSettings
import com.novelrealm.mobile.core.data.sheetreport.SourcePage
import com.novelrealm.mobile.core.data.source.RECORDED_SLUG
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.ScreenshotApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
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

private const val TITLE = "I Shall Seal the Heavens"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class MigrationListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var testbed: MigrationTestbed

    private suspend fun TestScope.viewModel(novels: String,
        search: MigrationSearchSettings = MigrationSearchSettings()): MigrationListViewModel {
        testbed = MigrationTestbed(folder.root, StandardTestDispatcher(testScheduler), backgroundScope)
        testbed.api.entries = listOf(libraryEdition(1, TITLE, "alpha", "/novels/$RECORDED_SLUG"),
            libraryEdition(3, "Nothing Like It", "alpha"))
        testbed.start()
        runCurrent()
        testbed.migrationPreferences.setSources(listOf(testbed.sourceId("Beta")))
        testbed.migrationPreferences.setSearchSettings(search)

        return MigrationListViewModel(testbed.editions, testbed.candidates, testbed.moves, testbed.migrationPreferences,
            testbed.picks, SavedStateHandle(mapOf("novelIds" to novels, "extraQuery" to "")))
    }

    private suspend fun MigrationListViewModel.searched() =
        uiState.first { !it.isLoading && it.items.none { item -> item.result == MatchResult.Searching } }

    @Test
    fun eachNovelShowsWhatTheTargetSourcesFound() = runTest {
        val state = viewModel("1,3").searched()
        val match = (state.items.first().result as? MatchResult.Found)?.candidate

        assertEquals("Alpha", state.items.first().sourceName)
        assertEquals("Beta" to "/novels/$RECORDED_SLUG", match?.sourceName to match?.novel?.url)
        assertEquals(MatchResult.NotFound, state.items.last().result)
        assertTrue(state.migrationComplete)
    }

    @Test
    fun migratingAllReportsEachMatchThenMovesItsEntryWithTheChaptersRead() = runTest {
        val model = viewModel("1")
        val edition = testbed.api.entries.first().edition

        testbed.api.onReading = { novelId ->
            LibraryReadingResponse(chapterCount = 1, chapters = listOf(ReadChapterResponse(bookmarked = false,
                chapterNumber = 1, id = 11, read = true, sourceNumber = null, title = "")), edition = edition,
                latestNumber = null, novelId = novelId)
        }

        testbed.chapterApi.onFindAllByEdition = { editionId ->
            listOf(ChapterResponse(address = null, chapterNumber = 1, createdAt = "2026-12-01T10:00:00Z",
                editionId = editionId, id = 101, novelId = REPORTED.novelId, title = "", publishedAt = null))
        }

        model.searched()
        model.onAction(MigrationListAction.MigrateAll(copy = false))
        model.uiState.first { it.finished }

        assertEquals(listOf(1L to LibraryEditionMoveRequest(categories = true,
            chapterMap = listOf(ChapterPairRequest(11, 101)), keepOldEntry = false, readChapters = true,
            toEditionId = REPORTED.editionId)), testbed.api.moves)
        assertEquals(listOf("beta"), testbed.sheets.map { it.siteKey })
        assertEquals(listOf(SourcePage(testbed.sourceId("Beta"), testbed.sheets.single().novel.url) to REPORTED),
            testbed.known)
    }

    @Test
    fun aMoveTheServerCannotFollowStaysInTheListWithItsReason() = runTest {
        val model = viewModel("1")

        testbed.reported = null
        model.searched()
        model.onAction(MigrationListAction.MigrateNow(1, copy = true))

        val item = model.uiState.first { it.items.first().error != null }.items.single()

        assertEquals(UiText.Resource(R.string.migration_unreported_message), item.error)
        assertEquals(emptyList<Any>(), testbed.api.moves)
        assertEquals(emptyList<Any>(), testbed.known)
        assertFalse(model.uiState.value.finished)
    }

    @Test
    fun theNovelsWithoutAMatchAreHiddenWhenAsked() = runTest {
        val search = MigrationSearchSettings(hideUnmatched = true, hideWithoutUpdates = false, deepSearch = false,
            prioritizeByChapters = false)

        val state = viewModel("1,3", search).searched()

        assertEquals(listOf(1L), state.items.map { it.id })
    }

    @Test
    fun aNovelPickedByHandBecomesItsMatch() = runTest {
        val model = viewModel("3")
        val novel = SNovel("/novels/$RECORDED_SLUG", TITLE)

        model.searched()
        testbed.picks.leave(MigrationPick(3, testbed.sourceId("Gamma"), novel))

        val state = model.uiState.first { it.items.single().result is MatchResult.Found }
        val match = (state.items.single().result as? MatchResult.Found)?.candidate

        assertEquals("Gamma", match?.sourceName)
        assertNull(testbed.picks.pick.value)
    }

    @Test
    fun skippingTheLastNovelLeavesTheList() = runTest {
        val model = viewModel("1")

        model.uiState.first { !it.isLoading }
        model.onAction(MigrationListAction.Skip(1))

        assertTrue(model.uiState.value.finished)
        assertEquals(emptyList<MigratingNovel>(), model.uiState.value.items)
    }
}
