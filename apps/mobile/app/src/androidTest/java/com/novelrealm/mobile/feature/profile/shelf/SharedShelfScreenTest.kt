package com.novelrealm.mobile.feature.profile.shelf

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.client.model.ShowcaseNovelResponse
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.R
import com.novelrealm.mobile.feature.profile.paging.ProfilePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SharedShelfScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun coverOnlyKeepsTheTitleOnTheTargetAndShowsTheListAtLargeText() {
        val book = ShowcaseNovelResponse("Mira", null, 7, "Rivages")
        val page = ProfilePage(items = listOf(book), loading = false)
        val layout = mutableStateOf(LibraryLayout.COVER_ONLY)
        val scale = mutableFloatStateOf(1f)
        val opened = mutableListOf<Long>()
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale.floatValue)) {
                NovelRealmTheme {
                    SharedShelfContent(SharedShelfUiState(page, layout.value), PaddingValues(), opened::add) {}
                }
            }
        }

        compose.onNodeWithText(book.title).assertDoesNotExist()
        compose.onNodeWithContentDescription(book.title).assertHasClickAction().performClick()
        assertEquals(listOf(book.id), opened)
        compose.runOnIdle { scale.floatValue = 2f }
        compose.onNodeWithText(book.author).assertIsDisplayed()
        compose.onNodeWithText(book.title).assertHasClickAction()

        compose.runOnIdle { scale.floatValue = 1f }
        listOf(LibraryLayout.COMFORTABLE, LibraryLayout.COMPACT, LibraryLayout.LIST).forEach {
            compose.runOnIdle { layout.value = it }
            compose.onNodeWithText(book.title).assertHasClickAction()
        }

        compose.onNodeWithText(book.author).assertIsDisplayed()
    }

    @Test
    fun appendRetryOccupiesItsOwnFullWidthRowInBothGridDensities() {
        val books = (1L..3L).map { ShowcaseNovelResponse("Mira", null, it, "Roman $it") }
        val page = ProfilePage(books, cursor = "more", loading = false, error = ApiResult.Error(null, "Offline"))
        val layout = mutableStateOf(LibraryLayout.COMPACT)
        val loads = mutableListOf<Boolean>()
        compose.setContent {
            NovelRealmTheme {
                SharedShelfContent(SharedShelfUiState(page, layout.value), PaddingValues(), {}, loads::add)
            }
        }

        fun bounds(index: Int) = compose.onNodeWithText(books[index].title).getUnclippedBoundsInRoot()

        assertEquals(bounds(0).top, bounds(2).top)

        val retry = compose.onNodeWithText(appString(R.string.common_retry))
        val center = retry.getUnclippedBoundsInRoot().let { (it.left + it.right) / 2 }
        assertTrue(center in bounds(1).left..bounds(1).right)
        retry.performClick()
        assertEquals(listOf(false), loads)

        compose.runOnIdle { layout.value = LibraryLayout.COMFORTABLE }
        assertEquals(bounds(0).top, bounds(1).top)
        assertTrue(bounds(2).top > bounds(0).top)
        assertTrue(retry.getUnclippedBoundsInRoot().top > bounds(2).bottom)
        assertEquals(center, retry.getUnclippedBoundsInRoot().let { (it.left + it.right) / 2 })
    }

    private fun appString(resource: Int) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(resource)
}
