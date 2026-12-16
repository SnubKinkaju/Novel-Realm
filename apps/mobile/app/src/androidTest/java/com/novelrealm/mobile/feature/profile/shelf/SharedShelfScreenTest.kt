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
import com.novelrealm.client.model.SharedShelfNovelResponse
import com.novelrealm.mobile.core.data.communitybook.CommunityBook
import com.novelrealm.mobile.core.data.communitybook.CommunityNovel
import com.novelrealm.mobile.core.data.communitybook.SiteNovel
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.preference.library.LibraryDisplayMode
import com.novelrealm.mobile.feature.profile.paging.ProfilePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SharedShelfScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun coverOnlyKeepsTheTitleOnTheTargetAndShowsTheListAtLargeText() {
        val book = book(entryId = 70, id = 7, title = "Rivages")
        val page = ProfilePage(items = listOf(book), loading = false)
        val layout = mutableStateOf<LibraryDisplayMode>(LibraryDisplayMode.CoverOnlyGrid)
        val scale = mutableFloatStateOf(1f)
        val opened = mutableListOf<Long>()
        val open: (CommunityBook) -> Unit = { opened += (it as CommunityNovel).serverNovelId }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale.floatValue)) {
                NovelRealmTheme {
                    SharedShelfContent(SharedShelfUiState(page, layout.value), PaddingValues(), open) {}
                }
            }
        }

        compose.onNodeWithText(book.title).assertDoesNotExist()
        compose.onNodeWithContentDescription(book.title).assertHasClickAction().performClick()
        assertEquals(listOf(7L), opened)
        compose.runOnIdle { scale.floatValue = 2f }
        compose.onNodeWithText(book.author).assertIsDisplayed()
        compose.onNodeWithText(book.title).assertHasClickAction()

        compose.runOnIdle { scale.floatValue = 1f }
        listOf(LibraryDisplayMode.ComfortableGrid, LibraryDisplayMode.CompactGrid, LibraryDisplayMode.List).forEach {
            compose.runOnIdle { layout.value = it }
            compose.onNodeWithText(book.title).assertHasClickAction()
        }

        compose.onNodeWithText(book.author).assertIsDisplayed()
    }

    @Test
    fun aNovelTheCatalogueDoesNotHoldYetOpensAtItsSiteAndAddress() {
        val book = book(entryId = 71, id = null, title = "Not reported yet")
        val opened = mutableListOf<CommunityBook>()
        compose.setContent {
            NovelRealmTheme {
                SharedShelfContent(SharedShelfUiState(ProfilePage(items = listOf(book), loading = false),
                    LibraryDisplayMode.ComfortableGrid), PaddingValues(), { opened += it }) {}
            }
        }

        compose.onNodeWithText(book.title).assertIsDisplayed().performClick()

        assertEquals(listOf(SiteNovel("romans", "/roman/71", book.title)), opened)
    }

    @Test
    fun appendRetryOccupiesItsOwnFullWidthRowInBothGridDensities() {
        val books = (1L..3L).map { book(entryId = it, id = it, title = "Roman $it") }
        val page = ProfilePage(books, cursor = "more", loading = false, error = ApiResult.Error(null, "Offline"))
        val layout = mutableStateOf<LibraryDisplayMode>(LibraryDisplayMode.CompactGrid)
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

        compose.runOnIdle { layout.value = LibraryDisplayMode.ComfortableGrid }
        assertEquals(bounds(0).top, bounds(1).top)
        assertTrue(bounds(2).top > bounds(0).top)
        assertTrue(retry.getUnclippedBoundsInRoot().top > bounds(2).bottom)
        assertEquals(center, retry.getUnclippedBoundsInRoot().let { (it.left + it.right) / 2 })
    }

    private fun book(entryId: Long, id: Long?, title: String) =
        SharedShelfNovelResponse(author = "Mira", coverImageUrl = null, entryId = entryId, id = id, novelRef = null,
            title = title, source = "romans", address = "/roman/$entryId")

    private fun appString(resource: Int) =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(resource)
}
