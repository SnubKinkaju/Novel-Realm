package com.novelrealm.mobile.feature.library.category

import androidx.compose.ui.test.hasText
import com.novelrealm.mobile.core.data.category.NewCategory
import com.novelrealm.mobile.core.data.library.LibraryTestbed
import com.novelrealm.mobile.core.database.DatabaseFixture
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Mihon's screen of the categories: a card each, with its handle, its rename and its delete buttons. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class CategoryScreenScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()
    @get:Rule val folder = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()

    @Test
    fun theCategoriesAreCardsInTheirOrder() {
        val viewModel = runBlocking {
            val testbed = LibraryTestbed(DatabaseFixture.open(), folder.root, dispatcher, CoroutineScope(dispatcher))

            testbed.categoryRepository.insertAll(listOf("À lire", "Été", "Hiver", "Favoris").map { NewCategory(it, 0) })
            CategoryViewModel(testbed.component.categoryEditRepository)
        }

        screenshots.provide(CategoryViewModel::class.java, viewModel)
        screenshots.capture("library-category-manager", {
            screenshots.compose.onAllNodes(hasText("Favoris")).fetchSemanticsNodes().isNotEmpty()
        }) { CategoryScreen({}) }

        assertEquals(listOf("À lire", "Été", "Hiver", "Favoris"), viewModel.uiState.value.categories.map { it.name })
    }
}
