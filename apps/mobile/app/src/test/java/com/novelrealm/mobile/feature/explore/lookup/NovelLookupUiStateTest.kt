package com.novelrealm.mobile.feature.explore.lookup

import com.novelrealm.mobile.core.network.ApiResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NovelLookupUiStateTest {
    @Test
    fun noFooterWhileNoPageIsPendingOrFailed() {
        assertNull(NovelLookupUiState().pageFooter)
        assertNull(NovelLookupUiState(isLoading = true, error = ApiResult.Error(500, "first page")).pageFooter)
    }

    @Test
    fun nextPageInFlightShowsTheLoadingFooter() {
        assertEquals(PageFooter.Loading, NovelLookupUiState(isLoadingMore = true).pageFooter)
    }

    @Test
    fun failedNextPageShowsItsErrorUntilTheRetryStarts() {
        val failure = ApiResult.Error(500, "injected")
        val failed = NovelLookupUiState(pageError = failure)

        assertEquals(PageFooter.Failed(failure), failed.pageFooter)
        assertEquals(PageFooter.Loading, failed.copy(isLoadingMore = true, pageError = null).pageFooter)
    }
}
