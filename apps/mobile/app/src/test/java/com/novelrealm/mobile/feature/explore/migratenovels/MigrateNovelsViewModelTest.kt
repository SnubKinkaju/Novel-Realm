package com.novelrealm.mobile.feature.explore.migratenovels

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.mobile.core.data.migration.MigrationTestbed
import com.novelrealm.mobile.core.data.migration.libraryEdition
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.ScreenshotApplication
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = ScreenshotApplication::class)
class MigrateNovelsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var testbed: MigrationTestbed

    private suspend fun TestScope.viewModel(): MigrateNovelsViewModel {
        testbed = MigrationTestbed(folder.root, StandardTestDispatcher(testScheduler), backgroundScope)

        testbed.api.entries = listOf(libraryEdition(1, "Zebra", "alpha"), libraryEdition(2, "apple", "alpha"),
            libraryEdition(3, "Other", "beta"))
        testbed.start()
        runCurrent()

        return MigrateNovelsViewModel(testbed.editions, testbed.extensions.index,
            SavedStateHandle(mapOf("siteKey" to "alpha")))
    }

    @Test
    fun theNovelsOfTheSourceAreListedByTitleUnderItsName() = runTest {
        val state = viewModel().uiState.first { !it.isLoading }

        assertEquals("Alpha", state.sourceName)
        assertEquals(listOf("apple", "Zebra"), state.novels.map { it.title })
    }

    @Test
    fun aNovelTogglesInTheSelectionAndTheSelectionClears() = runTest {
        val model = viewModel()

        model.uiState.first { !it.isLoading }
        listOf(1L, 2L, 1L).forEach { model.onAction(MigrateNovelsAction.ToggleSelection(it)) }

        val toggled = model.uiState.value.selection

        model.onAction(MigrateNovelsAction.ClearSelection)

        assertEquals(setOf(2L), toggled)
        assertEquals(emptySet<Long>(), model.uiState.value.selection)
    }

    @Test
    fun backFromAMigrationTheNovelsMovedOffTheSourceLeaveTheListAndTheSelection() = runTest {
        val model = viewModel()

        model.uiState.first { !it.isLoading }
        listOf(1L, 2L).forEach { model.onAction(MigrateNovelsAction.ToggleSelection(it)) }
        testbed.api.entries = listOf(libraryEdition(1, "Zebra", "beta"), libraryEdition(2, "apple", "alpha"))
        model.onAction(MigrateNovelsAction.Reload)
        runCurrent()

        assertEquals(listOf("apple"), model.uiState.value.novels.map { it.title })
        assertEquals(setOf(2L), model.uiState.value.selection)
    }

    @Test
    fun aLibraryThatFailedToLoadIsReadAgainOnRetry() = runTest {
        val model = viewModel()
        val entries = testbed.api.entries

        testbed.api.onList = { throw IOException("offline") }
        model.onAction(MigrateNovelsAction.Reload)
        runCurrent()

        val failed = model.uiState.value

        testbed.api.onList = { entries }
        model.onAction(MigrateNovelsAction.Reload)
        runCurrent()

        assertNotNull(failed.error)
        assertNull(model.uiState.value.error)
        assertEquals(listOf("apple", "Zebra"), model.uiState.value.novels.map { it.title })
    }
}
