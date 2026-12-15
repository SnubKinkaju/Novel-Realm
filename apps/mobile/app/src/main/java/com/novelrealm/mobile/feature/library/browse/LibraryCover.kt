// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.novelrealm.mobile.feature.library.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.LibraryItemResponse
import com.novelrealm.mobile.core.data.library.display.LibraryLayout
import com.novelrealm.mobile.core.designsystem.badge.Badge
import com.novelrealm.mobile.core.designsystem.badge.BadgeGroup
import com.novelrealm.mobile.core.designsystem.grid.ComfortableGridItem
import com.novelrealm.mobile.core.designsystem.grid.CompactGridItem
import com.novelrealm.mobile.core.designsystem.grid.ContinueReadingButton
import com.novelrealm.mobile.core.designsystem.grid.ContinueSize
import com.novelrealm.mobile.core.designsystem.grid.CoverBadges
import com.novelrealm.mobile.core.designsystem.grid.GridArtwork
import com.novelrealm.mobile.core.designsystem.grid.GridSelection
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.catalogcover.CoverListRow
import com.novelrealm.mobile.core.ui.catalogcover.CoverRowContent
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_BOOK
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_SQUARE
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.core.ui.novel.unreadDescription
import com.novelrealm.mobile.feature.library.overview.LibraryUiState
import com.novelrealm.mobile.feature.library.resume.coverPlayLabel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText

private const val READ_ALPHA = 0.6f

internal fun showCoverPlay(state: LibraryUiState, item: LibraryItemResponse): Boolean =
    state.display.coverPlay && !state.selecting && item.readChapters < item.totalChapters

internal fun LibraryItemResponse.unreadCount(): Long = (totalChapters - readChapters).coerceAtLeast(0)

/** One cover as the grid draws it: equal from one emission of the library to the next unless what it shows changed. */
@Immutable
internal data class LibraryCoverUiState(
    val id: Long,
    val title: String,
    val coverUrl: String?,
    val unread: Long,
    val alpha: Float = 1f,
    val unreadBadge: Long? = null,
    val downloadBadge: Int? = null,
    val selected: Boolean = false,
    val resume: CoverResume? = null,
    val headers: Map<String, String> = emptyMap(),
)

internal data class CoverResume(val chapterId: Long, val label: UiText)

internal fun LibraryUiState.coverOf(item: LibraryItemResponse): LibraryCoverUiState {
    val unread = item.unreadCount()
    val target = resumeTargets[item.novel.id]?.takeIf { showCoverPlay(this, item) }

    return LibraryCoverUiState(item.novel.id, item.novel.title, item.novel.coverImageUrl, unread,
        alpha = if (unread == 0L && item.totalChapters > 0) READ_ALPHA else 1f,
        unreadBadge = unread.takeIf { display.unreadBadge && it > 0 },
        downloadBadge = downloads.countOf(item.novel.id).takeIf { display.downloadBadge && it > 0 },
        selected = item.novel.id in selection,
        resume = target?.let { CoverResume(it.chapterId, coverPlayLabel(item.novel.title, it)) },
        headers = coverHeaders[item.novel.id].orEmpty())
}

private data class CoverActions(val click: () -> Unit, val hold: () -> Unit, val resume: (() -> Unit)?)

@Composable
internal fun LibraryCover(cover: LibraryCoverUiState, layout: LibraryLayout, onEvent: (PageEvent) -> Unit,
    modifier: Modifier = Modifier) {
    val actions = remember(cover.id, cover.resume?.chapterId, onEvent) {
        CoverActions({ onEvent(PageEvent.Press(cover.id)) }, { onEvent(PageEvent.Hold(cover.id)) },
            cover.resume?.let { target -> { onEvent(PageEvent.Resume(cover.id, target.chapterId)) } })
    }

    val unread = unreadDescription(cover.unread).resolve()
    val describe = modifier.semantics {
        selected = cover.selected
        stateDescription = unread

        if (layout == LibraryLayout.COVER_ONLY) contentDescription = cover.title
    }

    val art: @Composable BoxScope.() -> Unit = { Artwork(cover, COVER_RATIO_BOOK, Modifier.matchParentSize()) }
    val badge: @Composable RowScope.() -> Unit = { CountBadges(cover) }

    val artwork = GridArtwork(art, cover.title.takeUnless { layout == LibraryLayout.COVER_ONLY }, cover.alpha,
        CoverBadges(badge), actions.resume, resumeLabel = cover.resume?.label?.resolve()
            ?: stringResource(R.string.common_resume))
    val selection = GridSelection(cover.selected, actions.click, actions.hold)

    when (layout) {
        LibraryLayout.COMPACT, LibraryLayout.COVER_ONLY -> CompactGridItem(artwork, selection, describe)
        LibraryLayout.COMFORTABLE -> ComfortableGridItem(artwork, selection, describe)
        LibraryLayout.LIST -> CoverRow(cover, actions, describe)
    }
}

@Composable
private fun CoverRow(cover: LibraryCoverUiState, actions: CoverActions, modifier: Modifier = Modifier) {
    val color = if (cover.selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val content = CoverRowContent(cover.title, { artwork ->
        Artwork(cover, COVER_RATIO_SQUARE, artwork.alpha(cover.alpha))
    }, cover.alpha)

    CoverListRow(content, modifier.background(color).combinedClickable(onClick = actions.click,
        onLongClick = actions.hold)) {
        BadgeGroup { CountBadges(cover) }
        actions.resume?.let { resume ->
            Box(Modifier.padding(start = 8.dp)) {
                ContinueReadingButton(ContinueSize.Small, resume,
                    label = cover.resume?.label?.resolve() ?: stringResource(R.string.common_resume))
            }
        }
    }
}

/** Mihon's badges: the downloaded chapters in the tertiary colour, then the unread ones. */
@Composable
private fun CountBadges(cover: LibraryCoverUiState) {
    cover.downloadBadge?.let {
        val colors = MaterialTheme.colorScheme
        Badge(it.toString(), color = colors.tertiary, textColor = colors.onTertiary)
    }

    cover.unreadBadge?.let { Badge(it.toString()) }
}

@Composable
private fun Artwork(cover: LibraryCoverUiState, ratio: Float, modifier: Modifier = Modifier) {
    NovelCover(cover.coverUrl, null, modifier,
        CoverFrame(ratio, MaterialTheme.shapes.extraSmall, artworkKey = cover.id.toString(), headers = cover.headers,
            library = true))
}
