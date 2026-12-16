package com.novelrealm.mobile.feature.updates.filter

import com.novelrealm.mobile.core.data.category.CategoryRepository
import com.novelrealm.mobile.core.data.category.GetCategories
import com.novelrealm.mobile.core.data.category.NewCategory
import com.novelrealm.mobile.core.data.category.NovelCategoryRepository
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.preference.checkbox.TriStateFilter
import com.novelrealm.mobile.core.preference.store.InMemoryPreferenceStore
import com.novelrealm.mobile.core.preference.updates.UpdatesPreferences
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UpdatesSettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val preferences = UpdatesPreferences(InMemoryPreferenceStore())

    @Test
    fun eachFilterOfTheStateCyclesAnyIncludeExclude() = runTest {
        val fixture = DatabaseFixture.open()
        val viewModel = UpdatesSettingsViewModel(preferences,
            GetCategories(CategoryRepository(fixture.handler), NovelCategoryRepository(fixture.handler)))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        viewModel.onAction(UpdatesSettingsAction.Toggle(UpdatesFilterKind.Downloaded))
        viewModel.onAction(UpdatesSettingsAction.Toggle(UpdatesFilterKind.Unread))
        viewModel.onAction(UpdatesSettingsAction.Toggle(UpdatesFilterKind.Bookmarked))
        viewModel.onAction(UpdatesSettingsAction.Toggle(UpdatesFilterKind.Bookmarked))

        val state = viewModel.uiState.first { it.categories != null && it.bookmarked == TriStateFilter.ENABLED_NOT }

        assertEquals(TriStateFilter.ENABLED_IS, state.downloaded)
        assertEquals(TriStateFilter.ENABLED_IS, state.unread)
        assertEquals(TriStateFilter.DISABLED, state.started)
        assertEquals(TriStateFilter.ENABLED_IS, preferences.filterUnread.get())
    }

    @Test
    fun aCategoryIsIncludedThenExcludedThenLeftOut() = runTest {
        val fixture = DatabaseFixture.open()
        val categories = CategoryRepository(fixture.handler)
        val viewModel = UpdatesSettingsViewModel(preferences,
            GetCategories(categories, NovelCategoryRepository(fixture.handler)))

        categories.insert(NewCategory("Summer", 0))

        val summer = categories.getAll().single { !it.isSystemCategory }.id

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        viewModel.onAction(UpdatesSettingsAction.CycleCategory(summer))
        assertEquals(listOf(summer), preferences.filterIncludedCategories.get())
        assertEquals(TriStateFilter.ENABLED_IS, viewModel.stateOf(summer))

        viewModel.onAction(UpdatesSettingsAction.CycleCategory(summer))
        assertEquals(emptyList<Long>(), preferences.filterIncludedCategories.get())
        assertEquals(listOf(summer), preferences.filterExcludedCategories.get())
        assertEquals(TriStateFilter.ENABLED_NOT, viewModel.stateOf(summer))

        viewModel.onAction(UpdatesSettingsAction.CycleCategory(summer))
        assertEquals(emptyList<Long>(), preferences.filterExcludedCategories.get())
        assertEquals(TriStateFilter.DISABLED, viewModel.stateOf(summer))
    }

    private suspend fun UpdatesSettingsViewModel.stateOf(categoryId: Long): TriStateFilter? = uiState.first {
        it.categories?.any { category -> category.id == categoryId } == true
    }.categories?.single { it.id == categoryId }?.state
}
