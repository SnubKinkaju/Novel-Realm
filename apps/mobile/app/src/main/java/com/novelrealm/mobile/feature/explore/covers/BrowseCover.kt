// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.covers

import com.novelrealm.mobile.core.designsystem.grid.GridSelection
import com.novelrealm.mobile.core.designsystem.grid.GridArtwork
import com.novelrealm.mobile.core.designsystem.grid.CoverBadges
import com.novelrealm.mobile.core.ui.catalogcover.CoverListRow
import com.novelrealm.mobile.core.ui.catalogcover.CoverRowContent
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_BOOK
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_SQUARE
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import com.novelrealm.mobile.core.designsystem.badge.Badge
import com.novelrealm.mobile.core.designsystem.badge.BadgeGroup
import com.novelrealm.mobile.core.designsystem.grid.CompactGridItem
import com.novelrealm.mobile.core.designsystem.grid.ComfortableGridItem
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.novelrealm.client.model.NovelResponse
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.feature.explore.catalog.BrowseLayout
import com.novelrealm.mobile.feature.explore.catalog.ExploreAction

private const val FILED_ALPHA = 0.34f

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun BrowseCover(book: NovelResponse, layout: BrowseLayout, filed: Boolean, send: (ExploreAction) -> Unit) {
    val open = { send(ExploreAction.OpenNovel(book.id)) }
    val toggle = { send(ExploreAction.ToggleLibrary(book.id, book.title)) }
    val longLabel = stringResource(
        if (filed) com.novelrealm.mobile.R.string.explore_remove_library_description
        else com.novelrealm.mobile.R.string.explore_add_library_description,
    )

    val alpha = if (filed) FILED_ALPHA else 1f
    val square = layout == BrowseLayout.List
    val frame = CoverFrame(if (square) COVER_RATIO_SQUARE else COVER_RATIO_BOOK, MaterialTheme.shapes.extraSmall,
        artworkKey = book.id.toString())

    if (square) {
        val target = Modifier.fillMaxWidth().combinedClickable(
            onClick = open,
            onClickLabel = stringResource(com.novelrealm.mobile.R.string.common_open),
            onLongClick = toggle, onLongClickLabel = longLabel)
        BrowseListRow(book, frame, filed, target)

        return
    }

    val cover: @Composable BoxScope.() -> Unit = {
        NovelCover(book.coverImageUrl, null, Modifier.fillMaxSize(), frame)
    }
    val badge: (@Composable RowScope.() -> Unit)? = if (filed) { { LibraryBadge() } } else null
    val target = Modifier.semantics { onLongClick(label = longLabel, action = null) }

    if (layout == BrowseLayout.Compact) {
        CompactGridItem(GridArtwork(cover = cover, title = book.title, alpha = alpha, badges = CoverBadges(badge)),
            GridSelection(false, open, toggle),
            target)
    } else {
        ComfortableGridItem(GridArtwork(cover = cover, title = book.title, alpha = alpha, badges = CoverBadges(badge)),
            GridSelection(false, open, toggle),
            target)
    }
}

@Composable
private fun LibraryBadge(modifier: Modifier = Modifier) {
    val description = stringResource(com.novelrealm.mobile.R.string.explore_in_library_description)
    BadgeGroup(modifier.clearAndSetSemantics { contentDescription = description }) {
        Badge(Icons.Rounded.CollectionsBookmark)
    }
}

@Composable
private fun BrowseListRow(book: NovelResponse, frame: CoverFrame, filed: Boolean, modifier: Modifier = Modifier) {
    CoverListRow(CoverRowContent(book.title, { artwork ->
        NovelCover(book.coverImageUrl, null, artwork.alpha(if (filed) FILED_ALPHA else 1f), frame)
    }), modifier) {
        if (filed) LibraryBadge()
    }
}
