package com.novelrealm.mobile.feature.library.browse

import androidx.compose.ui.unit.Density
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.client.model.ReadingStatus
import com.novelrealm.mobile.core.data.library.display.LibraryDisplay
import com.novelrealm.mobile.core.data.library.display.MAX_LIBRARY_COLUMNS
import com.novelrealm.mobile.core.data.library.followedNovel
import com.novelrealm.mobile.core.designsystem.grid.LibraryGridLayout
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryPageTest {
    @Test
    fun automaticColumnsFollowTheAdaptiveGridAndItsOuterPadding() {
        val layout = LibraryGridLayout()
        with(Density(1f)) {
            val inset = layout.padding.calculateTopPadding().roundToPx()
            val gap = layout.gap.roundToPx()
            with(layout.columns) {
                assertEquals(2, calculateCrossAxisCellSizes(407 - 2 * inset, gap).size)
                assertEquals(3, calculateCrossAxisCellSizes(408 - 2 * inset, gap).size)
            }
        }
    }

    @Test
    fun explicitColumnCountsApplyToEachGridAndTheListAlwaysHasOneColumn() {
        val grid = LibraryGridLayout(requestedColumns = MAX_LIBRARY_COLUMNS)
        val list = LibraryGridLayout(list = true, requestedColumns = 3)
        with(Density(1f)) {
            with(grid.columns) { assertEquals(MAX_LIBRARY_COLUMNS, calculateCrossAxisCellSizes(800, 4).size) }
            with(list.columns) { assertEquals(1, calculateCrossAxisCellSizes(800, 0).size) }
        }
    }

    @Test
    fun aSavedTargetYieldsToSelectionTheDisplayPreferenceAndUpdatedReadCounts() {
        val item = LibraryItemResponse("date", emptyList(), "member", followedNovel(1), 0, ReadingStatus.READING, 3)
        val state = LibraryUiState(display = LibraryDisplay(coverPlay = true))

        assertEquals(true, showCoverPlay(state, item))
        assertEquals(false, showCoverPlay(state.copy(selection = setOf(1)), item))
        assertEquals(false, showCoverPlay(state.copy(display = LibraryDisplay(coverPlay = false)), item))
        assertEquals(false, showCoverPlay(state, item.copy(readChapters = 3)))
    }

    @Test
    fun aCoverChangesOnlyWithWhatItShows() {
        val read = LibraryItemResponse("date", emptyList(), "member", followedNovel(1), 3, ReadingStatus.READING, 3)
        val other = read.copy(novel = followedNovel(2), readChapters = 0)
        val state = LibraryUiState(display = LibraryDisplay(downloadBadge = true))
        val selected = state.copy(selection = setOf(2L), notices = emptyList(), loading = true)

        assertEquals(state.coverOf(read), selected.coverOf(read))
        assertEquals(true, selected.coverOf(other).selected)
        assertEquals(0.6f, state.coverOf(read).alpha)
        assertEquals(3L, state.coverOf(other).unreadBadge)
        assertEquals(null, state.coverOf(other).downloadBadge)
    }

    @Test
    fun aCoverIsAskedWithTheHeadersOfTheSourceOfItsNovel() {
        val read = LibraryItemResponse("date", emptyList(), "member", followedNovel(1), 0, ReadingStatus.READING, 3)
        val chikari = mapOf("Referer" to "https://chikari.moe/")
        val state = LibraryUiState(coverHeaders = mapOf(1L to chikari))

        assertEquals(chikari, state.coverOf(read).headers)
        assertEquals(emptyMap<String, String>(), state.coverOf(read.copy(novel = followedNovel(2))).headers)
    }

    @Test
    fun badgesCountOnlyUnreadChaptersAndDoNotGoNegativeDuringUpdates() {
        val item = LibraryItemResponse("date", emptyList(), "member", followedNovel(1), 1, ReadingStatus.READING, 4)
        assertEquals(3L, item.unreadCount())
        assertEquals(0L, item.copy(readChapters = 5).unreadCount())
    }
}
