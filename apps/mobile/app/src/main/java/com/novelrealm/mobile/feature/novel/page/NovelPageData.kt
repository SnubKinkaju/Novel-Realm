// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.novel.page

import com.novelrealm.mobile.core.designsystem.spacing.isTabletLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.feature.novel.detail.NovelDetailNavigation
import com.novelrealm.mobile.feature.novel.detail.NovelDetailUiState
import com.novelrealm.mobile.feature.novel.download.NovelDownloadUiState
import com.novelrealm.mobile.feature.novel.download.shownOf
import com.novelrealm.mobile.feature.novel.library.NovelLibraryUiState

internal data class NovelPageData(val page: NovelDetailUiState, val library: NovelLibraryUiState,
    val navigation: NovelDetailNavigation, val downloads: NovelDownloadUiState = NovelDownloadUiState()) {

    /**
     * As Mihon's entry, the page shows once the novel is known, and its chapters arrive under the refresh indicator.
     */
    val opening: Boolean get() = page.novel == null && page.isLoading

    /** The chapters of the list, in its order; the rows, the resume locator and the saved position all count these. */
    val chapters: List<ChapterResponse> by lazy(LazyThreadSafetyMode.NONE) { downloads.shownOf(page.orderedChapters) }
}

@Composable
@ReadOnlyComposable
internal fun usesTwoNovelPanes() = isTabletLayout()
