package com.novelrealm.mobile.feature.library.browse

import com.novelrealm.client.model.LibraryBrowseResponse
import com.novelrealm.client.model.PageResponseLibraryItemResponse
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.library.display.LibraryDisplay
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.text.UiText.Raw
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryFeedbackTest {
    private val page = LibraryBrowseResponse(PageResponseLibraryItemResponse(emptyList(), 0, 30, 0, 0), 0, emptyMap())

    @Test
    fun firstLoadShowsTheSameLoadingIndicatorWhateverTheSavedLayout() {
        val grid = LibraryUiState().feedbackState(false)
        val list = LibraryUiState(display = LibraryDisplay(layout = LibraryLayout.LIST)).feedbackState(false)

        assertEquals(true, grid.firstLoad)
        assertEquals(grid, list)
    }

    @Test
    fun theTabsWaitForTheGridSoThatOneLoadingStateCoversBoth() {
        val shelves = ShelfSummaryResponse(3, emptyList(), "order", 3, 0)

        assertEquals(true, LibraryUiState(summary = shelves).feedbackState(false).firstLoad)
        assertEquals(true, LibraryUiState(result = page).feedbackState(false).firstLoad)
        assertEquals(false, LibraryUiState(summary = shelves, result = page).feedbackState(false).firstLoad)
    }

    @Test
    fun aTabOrSearchLoadedAfterTheFirstPageKeepsTheTabsOnScreen() {
        val shelves = ShelfSummaryResponse(3, emptyList(), "order", 3, 0)
        val switching = LibraryUiState(summary = shelves, loading = true, lastSyncMillis = 1000)

        assertEquals(false, switching.feedbackState(false).firstLoad)
    }

    @Test
    fun aServerErrorOffersRetryAndKeepsAnyPageThatWasAlreadyLoaded() {
        val failed = LibraryUiState(error = Raw("Server unavailable"))
        val first = failed.feedbackState(false)
        val retained = failed.copy(result = page).feedbackState(false)

        assertEquals(Raw("Server unavailable"), first.detail)
        assertEquals(false, first.present)
        assertEquals(true, retained.present)
    }

    @Test
    fun aLostConnectionDatesTheRetainedPageAndSupportsAnOfflineColdStart() {
        val failed = LibraryUiState(error = Raw("Connection interrupted"), offline = true)
        val cold = failed.feedbackState(deviceOffline = true)
        val cached = failed.copy(result = page, lastSyncMillis = 1000).feedbackState(deviceOffline = true)

        assertEquals(false, cold.present)
        assertEquals(true, cold.offline)
        assertEquals(true, cached.present)
        assertEquals(1000L, cached.lastSyncMillis)
    }

    @Test
    fun aServerOutOfReachWhileTheDeviceIsOnlineIsAFailureOfTheLibrary() {
        val failed = LibraryUiState(error = UiText.Raw("Connection interrupted"), offline = true)
        val cold = failed.feedbackState(false)
        val cached = failed.copy(result = page, lastSyncMillis = 1000).feedbackState(false)

        assertEquals(false, cold.offline)
        assertEquals(false, cached.offline)
        assertEquals(true, cached.present)
    }
}
