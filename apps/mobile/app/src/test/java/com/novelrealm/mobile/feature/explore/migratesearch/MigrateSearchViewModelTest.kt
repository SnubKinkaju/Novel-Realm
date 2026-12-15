package com.novelrealm.mobile.feature.explore.migratesearch

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.model.LibraryEditionMoveRequest
import com.novelrealm.client.model.LibraryEditionMoveResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.mobile.core.data.migration.MigrationTestbed
import com.novelrealm.mobile.core.data.migration.REPORTED
import com.novelrealm.mobile.core.data.migration.libraryEdition
import com.novelrealm.mobile.core.data.migration.search.MigrationPick
import com.novelrealm.mobile.core.data.migration.settings.MigrationFlag
import com.novelrealm.mobile.core.data.source.RECORDED_SLUG
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.feature.explore.globalsearch.SearchItemResult
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.ScreenshotApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val TITLE = "I Shall Seal the Heavens"

private val NOVEL = SNovel("/novels/$RECORDED_SLUG", TITLE)

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class MigrateSearchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var testbed: MigrationTestbed

    private suspend fun TestScope.viewModel(fromList: Boolean): MigrateSearchViewModel {
        testbed = MigrationTestbed(folder.root, StandardTestDispatcher(testScheduler), backgroundScope)
        testbed.api.entries = listOf(libraryEdition(1, TITLE, "alpha", "/novels/$RECORDED_SLUG"))
        testbed.start()
        runCurrent()
        testbed.migrationPreferences.setSources(listOf(testbed.sourceId("Gamma"), testbed.sourceId("Beta")))

        return MigrateSearchViewModel(testbed.editions, testbed.candidates, testbed.moves, testbed.migrationPreferences,
            testbed.picks, SavedStateHandle(mapOf("novelId" to 1L, "fromList" to fromList)))
    }

    @Test
    fun theTitleIsSearchedOnTheTargetSourcesInTheirOrder() = runTest {
        val state = viewModel(fromList = false).uiState.first { state ->
            state.search.items.isNotEmpty() && state.search.items.none { it.result is SearchItemResult.Loading }
        }

        assertEquals(TITLE, state.search.searchQuery)
        assertEquals(listOf("Gamma", "Beta"), state.search.items.map { it.source.name })
    }

    @Test
    fun aPickFromTheListGoesBackToItsList() = runTest {
        val model = viewModel(fromList = true)

        model.onAction(MigrateSearchAction.Pick(testbed.sourceId("Beta"), NOVEL))

        assertEquals(MigrateSearchOutcome.Picked, model.uiState.value.outcome)
        assertEquals(MigrationPick(1, testbed.sourceId("Beta"), NOVEL), testbed.picks.pick.value)
    }

    @Test
    fun aPickFromTheNovelPageMovesItWithTheDataChosen() = runTest {
        val model = viewModel(fromList = false)

        testbed.api.onMove = { _, request ->
            LibraryEditionMoveResponse(addedAt = "2026-12-01T10:00:00Z", editionId = request.toEditionId,
                novelId = REPORTED.novelId, status = ReadingStatus.READING)
        }

        model.onAction(MigrateSearchAction.Pick(testbed.sourceId("Beta"), NOVEL))
        model.onAction(MigrateSearchAction.ToggleFlag(MigrationFlag.Categories))
        model.onAction(MigrateSearchAction.Migrate(copy = true))

        val state = model.uiState.first { it.outcome != null }

        assertEquals(MigrateSearchOutcome.Migrated(REPORTED.novelId), state.outcome)
        assertEquals(LibraryEditionMoveRequest(categories = false, chapterMap = emptyList(), keepOldEntry = true,
            readChapters = true, toEditionId = REPORTED.editionId), testbed.api.moves.single().second)
        assertEquals(setOf(MigrationFlag.Chapters), testbed.migrationPreferences.flags.value)
    }
}
