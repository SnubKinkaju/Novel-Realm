package com.novelrealm.mobile.feature.library.category

import com.novelrealm.mobile.core.data.library.LibraryTestbed
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.core.database.FAVORITE_TIME
import com.novelrealm.mobile.core.database.novel
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CategoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private suspend fun TestScope.shown(): Pair<LibraryTestbed, CategoryViewModel> {
        val testbed = LibraryTestbed(DatabaseFixture.open(), folder.root, mainDispatcherRule.dispatcher,
            backgroundScope)
        val viewModel = CategoryViewModel(testbed.component.categoryEditRepository)

        backgroundScope.launch { viewModel.uiState.collect {} }
        runCurrent()

        return testbed to viewModel
    }

    private fun CategoryViewModel.names() = uiState.value.categories.map { it.name }

    @Test
    fun theScreenListsTheMembersCategoriesInTheirOrderWithoutTheDefaultOne() = runTest {
        val (_, viewModel) = shown()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(emptyList<String>(), viewModel.names())

        listOf("Summer", "Winter", "Spring").forEach { viewModel.onAction(CategoryAction.Create(it)) }
        runCurrent()

        assertEquals(listOf("Summer", "Winter", "Spring"), viewModel.names())
    }

    @Test
    fun aCategoryIsRenamedMovedAndDeleted() = runTest {
        val (testbed, viewModel) = shown()

        listOf("Summer", "Winter", "Spring").forEach { viewModel.onAction(CategoryAction.Create(it)) }
        runCurrent()

        val categories = testbed.categories()

        viewModel.onAction(CategoryAction.Rename(categories.getValue("Summer"), "Autumn"))
        viewModel.onAction(CategoryAction.ChangeOrder(categories.getValue("Spring"), 0))
        runCurrent()

        assertEquals(listOf("Spring", "Autumn", "Winter"), viewModel.names())

        viewModel.onAction(CategoryAction.Delete(categories.getValue("Winter").id))
        runCurrent()

        assertEquals(listOf("Spring", "Autumn"), viewModel.names())
    }

    @Test
    fun deletingACategoryKeepsItsNovelsInTheLibrary() = runTest {
        val (testbed, viewModel) = shown()
        val river = testbed.fixture.novel("River")

        viewModel.onAction(CategoryAction.Create("Summer"))
        runCurrent()

        val summer = testbed.categories().getValue("Summer")

        testbed.novelCategoryRepository.setNovelCategories(river.id, listOf(summer.id))
        viewModel.onAction(CategoryAction.Delete(summer.id))
        runCurrent()

        assertEquals(emptyList<String>(), viewModel.names())
        assertEquals(FAVORITE_TIME, testbed.novelRepository.getNovelById(river.id).favoriteAt)
    }

    @Test
    fun theDialogShownIsTheLastAskedAndDismissingClearsIt() = runTest {
        val (_, viewModel) = shown()

        viewModel.onAction(CategoryAction.ShowDialog(CategoryDialog.Create))

        assertEquals(CategoryDialog.Create, viewModel.uiState.value.dialog)

        viewModel.onAction(CategoryAction.DismissDialog)

        assertNull(viewModel.uiState.value.dialog)
    }
}
