// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/browse/components/
// BrowseSourceComfortableGrid.kt, BrowseSourceCompactGrid.kt, BrowseSourceList.kt (the items) and
// InLibraryBadge.kt.
// Modified for Novel Realm: the covers of the Nr* kit, for a novel as its site lists it, asked with the headers of its
// source; a novel the server knows shows its rating, or its readers before any rating, and one in the library is
// dimmed as in Mihon; a novel held shows a wait while its sheet is reported.
package com.novelrealm.mobile.feature.explore.novelgrid

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.sheetreport.KnownNovel
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.designsystem.badge.Badge
import com.novelrealm.mobile.core.designsystem.badge.BadgeGroup
import com.novelrealm.mobile.core.designsystem.grid.ComfortableGridItem
import com.novelrealm.mobile.core.designsystem.grid.CompactGridItem
import com.novelrealm.mobile.core.designsystem.grid.CoverBadges
import com.novelrealm.mobile.core.designsystem.grid.GridArtwork
import com.novelrealm.mobile.core.designsystem.grid.GridSelection
import com.novelrealm.mobile.core.designsystem.placeholder.NrProgress
import com.novelrealm.mobile.core.ui.catalogcover.CoverListRow
import com.novelrealm.mobile.core.ui.catalogcover.CoverRowContent
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_BOOK
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_SQUARE
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover

/** Mihon's alpha of the cover of a manga of the library in a browse. */
private const val IN_LIBRARY_ALPHA = 0.34f

/**
 * How a novel of a site shows: the display mode, what the server [known] of it, whether it is [inLibrary], the
 * [headers] its cover is asked with, and whether it is [busy] being added to the library or removed from it.
 */
@Immutable
internal data class SourceCoverLook(
    val layout: BrowseLayout,
    val known: KnownNovel? = null,
    val inLibrary: Boolean = false,
    val headers: Map<String, String> = emptyMap(),
    val busy: Boolean = false,
)

/** A novel of a site in one of the display modes; a tap opens it, and a long press does what [selection] holds. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SourceCover(novel: SNovel, look: SourceCoverLook, selection: GridSelection,
    modifier: Modifier = Modifier) {
    val square = look.layout == BrowseLayout.List
    val frame = CoverFrame(if (square) COVER_RATIO_SQUARE else COVER_RATIO_BOOK, MaterialTheme.shapes.extraSmall,
        artworkKey = novel.url, headers = look.headers)
    val alpha = if (look.inLibrary) IN_LIBRARY_ALPHA else 1f
    val shown = look.known?.takeIf { !look.inLibrary && (it.readerCount > 0 || it.ratingCount > 0) }
    val badges = CoverBadges(start = inLibraryBadge.takeIf { look.inLibrary },
        end = shown?.let { known -> { KnownBadges(known) } })

    if (square) {
        val row = CoverRowContent(novel.title, { artwork ->
            Box(artwork, contentAlignment = Alignment.Center) {
                NovelCover(novel.thumbnailUrl, null, Modifier.fillMaxSize().alpha(alpha), frame)
                BusyMark(look.busy)
            }
        }, titleAlpha = alpha)

        CoverListRow(row, modifier.fillMaxWidth().combinedClickable(onClickLabel = stringResource(R.string.common_open),
            onLongClickLabel = selection.holdLabel, onLongClick = selection.hold, onClick = selection.open)) {
            badges.start?.let { BadgeGroup(content = it) }
        }

        return
    }

    val cover: @Composable BoxScope.() -> Unit = {
        NovelCover(novel.thumbnailUrl, null, Modifier.fillMaxSize(), frame)
        BusyMark(look.busy, Modifier.align(Alignment.Center))
    }

    val art = GridArtwork(cover = cover, title = novel.title, alpha = alpha, badges = badges)

    if (look.layout == BrowseLayout.Compact) CompactGridItem(art, selection, modifier)
    else ComfortableGridItem(art, selection, modifier)
}

private val inLibraryBadge: @Composable RowScope.() -> Unit = { Badge(Icons.Outlined.CollectionsBookmark) }

/** The wait of a long press, which reads the novel on its site and reports it before the library takes it. */
@Composable
private fun BusyMark(busy: Boolean, modifier: Modifier = Modifier) {
    if (busy) NrProgress(modifier)
}

/** The rating of the novel once rated, else how many members read it: one badge fits the narrowest cover. */
@Composable
private fun RowScope.KnownBadges(known: KnownNovel) {
    if (known.ratingCount > 0) {
        Badge(Icons.Rounded.Star, color = MaterialTheme.colorScheme.tertiary,
            iconColor = MaterialTheme.colorScheme.onTertiary)
        Badge(stringResource(R.string.explore_rating_badge, known.averageRating),
            color = MaterialTheme.colorScheme.tertiary, textColor = MaterialTheme.colorScheme.onTertiary)
    } else {
        Badge(Icons.Rounded.Person)
        Badge(known.readerCount.toString())
    }
}
