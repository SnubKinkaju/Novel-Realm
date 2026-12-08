package com.novelrealm.mobile.feature.explore.results

import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.explore.catalog.ExploreUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageFooterTest {
    @Test
    fun noFooterWhileNoPageIsPendingOrFailed() {
        assertNull(ExploreUiState().pageFooter)
        assertNull(ExploreUiState(isLoading = true, error = ApiResult.Error(500, "first page")).pageFooter)
    }

    @Test
    fun nextPageInFlightShowsTheLoadingFooter() {
        assertEquals(PageFooter.Loading, ExploreUiState(isLoadingMore = true).pageFooter)
    }

    @Test
    fun failedNextPageShowsItsErrorUntilTheRetryStarts() {
        val failure = ApiResult.Error(500, "injected")
        val failed = ExploreUiState(pageError = failure)

        assertEquals(PageFooter.Failed(failure), failed.pageFooter)
        assertEquals(PageFooter.Loading, failed.copy(isLoadingMore = true, pageError = null).pageFooter)
    }
}
