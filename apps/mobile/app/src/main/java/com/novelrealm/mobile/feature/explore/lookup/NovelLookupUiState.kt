package com.novelrealm.mobile.feature.explore.lookup

import com.novelrealm.client.model.NovelResponse
import com.novelrealm.client.model.PageResponseNovelResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.error.catalogueText
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.ui.error.withoutStatusText
import java.net.HttpURLConnection.HTTP_UNAUTHORIZED

/** The novels the members use that match a term or a genre, page by page, from the server. */
data class NovelLookupUiState(
    val novels: List<NovelResponse> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: ApiResult.Error? = null,
    val pageError: ApiResult.Error? = null,
    val endReached: Boolean = false,
    val nextPage: Int = 0,
) {
    val canLoadNextPage get() = novels.isNotEmpty() && error == null && !isLoading && !isLoadingMore && !endReached

    val pageFooter: PageFooter?
        get() = when {
            isLoadingMore -> PageFooter.Loading
            pageError != null -> PageFooter.Failed(pageError)
            else -> null
        }

    fun withPage(page: PageResponseNovelResponse, first: Boolean): NovelLookupUiState {
        val books = if (first) page.content else novels + page.content

        return copy(novels = books.distinctBy { it.id }, isLoading = false, isLoadingMore = false,
            endReached = page.page + 1 >= page.totalPages, error = null, pageError = null, nextPage = page.page + 1)
    }

    fun withFailure(failure: ApiResult.Error, first: Boolean): NovelLookupUiState =
        if (first) copy(isLoading = false, error = failure) else copy(isLoadingMore = false, pageError = failure)
}

/** What closes the list while it pages. */
sealed interface PageFooter {
    data object Loading : PageFooter

    data class Failed(val error: ApiResult.Error) : PageFooter
}

internal fun ApiResult.Error.displayMessage(): UiText = catalogueText() ?: when (code) {
    null -> withoutStatusText(UiText.Resource(R.string.explore_connection_unavailable_message))
    HTTP_UNAUTHORIZED -> toUiText()
    else -> UiText.Resource(R.string.explore_load_failed_message)
}
