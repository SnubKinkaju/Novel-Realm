package com.novelrealm.mobile.feature.explore.lookup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.row.ThumbnailArtworkSize
import com.novelrealm.mobile.core.designsystem.row.ThumbnailText
import com.novelrealm.mobile.core.designsystem.row.ThumbnailTextRow
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_SQUARE
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.core.ui.paging.LoadMoreEffect

@Composable
internal fun NovelLookupScreen(route: NovelLookupRoute, navigation: NovelLookupNavigation,
    model: NovelLookupViewModel = viewModel(factory = NovelLookupViewModel.Factory)) {
    val page by model.uiState.collectAsStateWithLifecycle()

    LookupResults(route.term, page, navigation, model::onAction)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LookupResults(term: String, page: NovelLookupUiState, navigation: NovelLookupNavigation,
    onAction: (NovelLookupAction) -> Unit) {
    val list = rememberLazyListState()

    if (page.canLoadNextPage && page.pageError == null) LoadMoreEffect(list) { onAction(NovelLookupAction.LoadMore) }

    Scaffold(bars = ScaffoldBars(topBar = { scroll ->
        AppBar(term, options = AppBarOptions(navigateUp = navigation.onBack, scrollBehavior = scroll))
    })) { inset ->
        Box(Modifier.fillMaxSize().padding(inset)) {
            when {
                page.isLoading -> LoadingScreen()
                page.error != null || page.novels.isEmpty() ->
                    ResultMessage(page.error,
                        stringResource(com.novelrealm.mobile.R.string.common_no_results_empty)) {
                        onAction(NovelLookupAction.Retry)
                    }
                else -> LazyColumn(state = list) {
                    items(page.novels, key = { it.id }) { book ->
                        ThumbnailTextRow(ThumbnailText(book.title, book.author),
                            Modifier.clickable(
                                onClickLabel = stringResource(com.novelrealm.mobile.R.string.common_open),
                            ) { navigation.onOpen(book.id) }) {
                            val frame = CoverFrame(COVER_RATIO_SQUARE, MaterialTheme.shapes.extraSmall,
                                artworkKey = book.id.toString())
                            NovelCover(book.coverImageUrl, null, Modifier.size(ThumbnailArtworkSize), frame)
                        }
                    }

                    page.pageFooter?.let { footer ->
                        item("footer") { PageFooterItem(footer) { onAction(NovelLookupAction.LoadMore) } }
                    }
                }
            }
        }
    }
}
