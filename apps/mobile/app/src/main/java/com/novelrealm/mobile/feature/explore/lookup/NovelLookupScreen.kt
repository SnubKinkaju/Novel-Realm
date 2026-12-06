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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
import com.novelrealm.mobile.feature.explore.catalog.ExploreAction
import com.novelrealm.mobile.feature.explore.catalog.ExploreUiState
import com.novelrealm.mobile.feature.explore.catalog.ExploreViewModel
import com.novelrealm.mobile.feature.explore.filters.ExploreFilters
import com.novelrealm.mobile.feature.explore.results.PageFooterItem
import com.novelrealm.mobile.feature.explore.results.ResultMessage
import com.novelrealm.mobile.feature.explore.results.pageFooter

@Composable
internal fun NovelLookupScreen(route: NovelLookupRoute, navigation: NovelLookupNavigation,
    model: ExploreViewModel = viewModel(factory = ExploreViewModel.Factory)) {
    val page by model.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(route) {
        val genreId = route.genreId

        if (genreId != null) {
            model.onAction(ExploreAction.EditFilters(ExploreFilters(included = setOf(genreId))))
            model.onAction(ExploreAction.ApplyFilters)
        } else {
            model.onAction(ExploreAction.ChangeQuery(route.term))
        }
    }

    LookupResults(route.term, page, navigation, model::onAction)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LookupResults(term: String, page: ExploreUiState, navigation: NovelLookupNavigation,
    onAction: (ExploreAction) -> Unit) {
    val list = rememberLazyListState()

    if (page.canLoadNextPage && page.pageError == null) LoadMoreEffect(list) { onAction(ExploreAction.LoadMore) }

    Scaffold(bars = ScaffoldBars(topBar = { scroll ->
        AppBar(term, options = AppBarOptions(navigateUp = navigation.onBack, scrollBehavior = scroll))
    })) { inset ->
        Box(Modifier.fillMaxSize().padding(inset)) {
            when {
                page.isLoading -> LoadingScreen()
                page.error != null || page.novels.isEmpty() ->
                    ResultMessage(page.error, "Aucun résultat trouvé") { onAction(ExploreAction.Retry) }
                else -> LazyColumn(state = list) {
                    items(page.novels, key = { it.id }) { book ->
                        ThumbnailTextRow(ThumbnailText(book.title, book.author),
                            Modifier.clickable(onClickLabel = "Ouvrir") { navigation.onOpen(book.id) }) {
                            val frame = CoverFrame(COVER_RATIO_SQUARE, MaterialTheme.shapes.extraSmall,
                                artworkKey = book.id.toString())
                            NovelCover(book.coverImageUrl, null, Modifier.size(ThumbnailArtworkSize), frame)
                        }
                    }

                    page.pageFooter?.let { footer ->
                        item("footer") { PageFooterItem(footer) { onAction(ExploreAction.LoadMore) } }
                    }
                }
            }
        }
    }
}
