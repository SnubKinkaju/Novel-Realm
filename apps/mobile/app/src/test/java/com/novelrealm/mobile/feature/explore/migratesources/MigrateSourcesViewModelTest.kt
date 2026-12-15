package com.novelrealm.mobile.feature.explore.migratesources

import com.novelrealm.mobile.core.data.migration.MigrationTestbed
import com.novelrealm.mobile.core.data.migration.libraryEdition
import com.novelrealm.mobile.core.data.migration.settings.MigrationSortDirection
import com.novelrealm.mobile.core.data.migration.settings.MigrationSortMode
import com.novelrealm.mobile.testing.MainDispatcherRule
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
import java.io.IOException

class MigrateSourcesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var testbed: MigrationTestbed

    private suspend fun TestScope.viewModel(): MigrateSourcesViewModel {
        testbed = MigrationTestbed(folder.root, StandardTestDispatcher(testScheduler), backgroundScope)
        testbed.api.entries = listOf(libraryEdition(1, "One", "beta"), libraryEdition(2, "Two", "alpha"),
            libraryEdition(3, "Three", "beta"), libraryEdition(4, "Four", "gone"))
        testbed.start(added = listOf("alpha", "beta"))
        runCurrent()

        return MigrateSourcesViewModel(testbed.editions, testbed.extensions.index, testbed.preferences,
            testbed.migrationPreferences)
    }

    private fun MigrateSourcesViewModel.rows() = uiState.value.items.map { Triple(it.name, it.count, it.installed) }

    @Test
    fun theSourcesOfTheLibraryComeWithTheirCountsThoseNotInstalledFirst() = runTest {
        val model = viewModel()

        model.uiState.first { !it.isLoading }

        assertEquals(listOf(Triple("gone", 1, false), Triple("Alpha", 1, true), Triple("Beta", 2, true)), model.rows())
    }

    @Test
    fun theOrderByCountDescendingIsKeptForTheNextVisit() = runTest {
        val model = viewModel()

        model.uiState.first { !it.isLoading }
        model.onAction(MigrateSourcesAction.ToggleSortMode)
        model.onAction(MigrateSourcesAction.ToggleSortDirection)
        model.uiState.first { it.sortDirection == MigrationSortDirection.Descending }

        assertEquals(listOf("Beta", "Alpha", "gone"), model.uiState.value.items.map { it.name })
        assertEquals(MigrationSortMode.Total, testbed.migrationPreferences.sortMode.value)
        assertEquals(MigrationSortDirection.Descending, testbed.migrationPreferences.sortDirection.value)
    }

    @Test
    fun aFailedReadShowsItsErrorUntilARefreshReadsTheLibrary() = runTest {
        val model = viewModel().also { testbed.api.onList = { throw IOException("offline") } }

        model.onAction(MigrateSourcesAction.Refresh)

        assertNotNull(model.uiState.first { it.error != null }.error)

        testbed.api.onList = { testbed.api.entries }
        model.onAction(MigrateSourcesAction.Refresh)

        val state = model.uiState.first { it.error == null && it.items.isNotEmpty() }

        assertNull(state.error)
        assertEquals(3, state.items.size)
    }
}
