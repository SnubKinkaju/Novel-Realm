// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.results

import androidx.compose.runtime.Composable
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.paging.NrLoadingFooter
import com.novelrealm.mobile.core.designsystem.paging.NrPageError
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.explore.catalog.ExploreUiState
import com.novelrealm.mobile.feature.explore.catalog.displayMessage

/** What closes a list of results while it pages. */
internal sealed interface PageFooter {
    data object Loading : PageFooter

    data class Failed(val error: ApiResult.Error) : PageFooter
}

internal val ExploreUiState.pageFooter: PageFooter?
    get() = when {
        isLoadingMore -> PageFooter.Loading
        pageError != null -> PageFooter.Failed(pageError)
        else -> null
    }

/** The footer row of a list or a grid of results. */
@Composable
internal fun PageFooterItem(footer: PageFooter, retry: () -> Unit) {
    when (footer) {
        PageFooter.Loading -> NrLoadingFooter()
        is PageFooter.Failed -> NrPageError(footer.error.displayMessage().resolve(), retry)
    }
}
