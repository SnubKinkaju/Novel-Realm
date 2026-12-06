package com.novelrealm.mobile.feature.library.browse

import com.novelrealm.client.model.LibraryBrowseResponse
import com.novelrealm.client.model.PageResponseLibraryItemResponse
import com.novelrealm.client.model.ShelfSummaryResponse
import com.novelrealm.mobile.core.data.library.display.LibraryDisplay
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryFeedbackTest {
    private val page = LibraryBrowseResponse(PageResponseLibraryItemResponse(emptyList(), 0, 30, 0, 0), 0, emptyMap())

    @Test
    fun firstLoadShowsTheSameLoadingIndicatorWhateverTheSavedLayout() {
        val grid = libraryFeedback(LibraryUiState()) {}
        val list = libraryFeedback(LibraryUiState(display = LibraryDisplay(layout = LibraryLayout.LIST))) {}

        assertEquals(NrPhase.Loading(), grid.phase)
        assertEquals(NrPhase.Loading(), list.phase)
    }

    @Test
    fun theTabsWaitForTheGridSoThatOneLoadingStateCoversBoth() {
        val shelves = ShelfSummaryResponse(3, emptyList(), "order", 3, 0)

        assertEquals(NrPhase.Loading(), libraryFeedback(LibraryUiState(summary = shelves)) {}.phase)
        assertEquals(NrPhase.Loading(), libraryFeedback(LibraryUiState(result = page)) {}.phase)
        assertEquals(NrPhase.Content, libraryFeedback(LibraryUiState(summary = shelves, result = page)) {}.phase)
    }

    @Test
    fun aTabOrSearchLoadedAfterTheFirstPageKeepsTheTabsOnScreen() {
        val shelves = ShelfSummaryResponse(3, emptyList(), "order", 3, 0)
        val switching = LibraryUiState(summary = shelves, loading = true, lastSyncMillis = 1000)

        assertEquals(NrPhase.Content, libraryFeedback(switching) {}.phase)
    }

    @Test
    fun aServerErrorOffersRetryAndKeepsAnyPageThatWasAlreadyLoaded() {
        val events = mutableListOf<LibraryAction>()
        val failed = LibraryUiState(error = "Indisponible")
        val first = libraryFeedback(failed, send = events::add).phase as NrPhase.Error
        val retained = libraryFeedback(failed.copy(result = page), send = events::add)
        first.message.action?.onClick?.invoke()

        assertEquals(listOf(LibraryAction.Refresh), events)
        assertEquals(NrPhase.Content, retained.phase)
        assertEquals("Indisponible", retained.banner?.detail)
    }

    @Test
    fun aLostConnectionDatesTheRetainedPageAndSupportsAnOfflineColdStart() {
        val failed = LibraryUiState(error = "Connexion interrompue", offline = true)
        val cold = libraryFeedback(failed, deviceOffline = true) {}.phase as NrPhase.Offline
        val cached = libraryFeedback(failed.copy(result = page, lastSyncMillis = 1000), deviceOffline = true) {}
            .phase as NrPhase.Offline

        assertEquals(false, cold.hasContent)
        assertEquals(true, cached.hasContent)
        assertTrue(cached.message.detail.startsWith("Dernière synchronisation le "))
    }

    @Test
    fun aServerOutOfReachWhileTheDeviceIsOnlineIsAFailureOfTheLibrary() {
        val failed = LibraryUiState(error = "Connexion interrompue", offline = true)
        val cold = libraryFeedback(failed) {}
        val cached = libraryFeedback(failed.copy(result = page, lastSyncMillis = 1000)) {}

        assertEquals("Bibliothèque indisponible", (cold.phase as NrPhase.Error).message.title)
        assertEquals(NrPhase.Content, cached.phase)
        assertEquals("Bibliothèque indisponible", cached.banner?.title)
    }
}
