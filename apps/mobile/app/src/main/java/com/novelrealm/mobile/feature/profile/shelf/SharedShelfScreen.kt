package com.novelrealm.mobile.feature.profile.shelf

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.ShowcaseNovelResponse
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.grid.ComfortableGridItem
import com.novelrealm.mobile.core.designsystem.grid.CompactGridItem
import com.novelrealm.mobile.core.designsystem.grid.GridArtwork
import com.novelrealm.mobile.core.designsystem.grid.GridSelection
import com.novelrealm.mobile.core.designsystem.grid.LazyLibraryGrid
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelArtwork
import com.novelrealm.mobile.core.ui.novel.NovelGridActions
import com.novelrealm.mobile.core.ui.novel.NovelGridCard
import com.novelrealm.mobile.core.ui.novel.NrNovelCard
import com.novelrealm.mobile.core.ui.novel.NrNovelCardSpec
import com.novelrealm.mobile.core.ui.novel.NrNovelLayout
import com.novelrealm.mobile.feature.profile.overview.accountFeedback
import com.novelrealm.mobile.feature.profile.paging.ProfilePageFooter

@Composable
fun SharedShelfScreen(route: SharedShelfRoute, navigation: SharedShelfNavigation, modifier: Modifier = Modifier,
    viewModel: SharedShelfViewModel = viewModel(factory = SharedShelfViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReloadEffect(returnsOnly = true) { viewModel.onAction(SharedShelfAction.Returned) }

    val page = state.page
    val firstPage = page.items.isEmpty() && page.cursor == null && !page.empty
    val load = { first: Boolean -> viewModel.onAction(SharedShelfAction.Load(first)) }
    val feedback = accountFeedback(page.error.takeIf { firstPage }, !firstPage) { load(true) }

    NrScreen(NrFrame.Detail(NrTopBarSpec(route.name, navigation.onBack)), feedback, modifier) { padding ->
        SharedShelfContent(state, padding, navigation.onNovel, load)
    }
}

@Composable
internal fun SharedShelfContent(state: SharedShelfUiState, padding: PaddingValues, open: (Long) -> Unit,
    load: (Boolean) -> Unit) {
    val page = state.page
    val layout = if (LocalDensity.current.fontScale >= LARGE_TEXT) LibraryLayout.LIST else state.layout
    val columns = when (layout) {
        LibraryLayout.COMFORTABLE -> 2
        LibraryLayout.COMPACT, LibraryLayout.COVER_ONLY -> DENSE_COLUMNS
        LibraryLayout.LIST -> 1
    }

    if (page.empty) {
        EmptyScreen(stringResource(R.string.profile_shelf_empty),
            Modifier.fillMaxSize().padding(padding), actions = null)

        return
    }

    LazyLibraryGrid(columns, contentPadding = padding) {
        items(page.items, key = { it.id }) { book ->
            ShelfBook(book, layout) { open(book.id) }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            ProfilePageFooter(page, load)
        }
    }
}

@Composable
private fun ShelfBook(book: ShowcaseNovelResponse, layout: LibraryLayout, open: () -> Unit) {
    if (layout == LibraryLayout.LIST) {
        NrNovelCard(NrNovelCardSpec(NovelGridCard(book.title, book.coverImageUrl, book.author),
            NrNovelLayout.List, artworkKey = book.id.toString()), NovelGridActions(open), Modifier.fillMaxWidth())

        return
    }

    val coverOnly = layout == LibraryLayout.COVER_ONLY
    val art = GridArtwork(title = book.title.takeUnless { coverOnly }, cover = {
        NovelArtwork(book.coverImageUrl, null, Modifier.fillMaxSize(),
            CoverFrame(shape = MaterialTheme.shapes.extraSmall, artworkKey = book.id.toString()))
    })

    val selection = GridSelection(false, open, null)

    if (layout == LibraryLayout.COMFORTABLE) {
        ComfortableGridItem(art, selection)
    } else {
        val target = if (coverOnly) Modifier.semantics { contentDescription = book.title } else Modifier
        CompactGridItem(art, selection, target)
    }
}

private const val LARGE_TEXT = 1.8f
private const val DENSE_COLUMNS = 3
