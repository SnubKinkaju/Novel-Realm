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
// BrowseSourceComfortableGrid.kt, BrowseSourceCompactGrid.kt and BrowseSourceList.kt (the items).
// Modified for Novel Realm: the covers of the Nr* kit, for the row of a novel a site lists, fetched as Mihon's covers;
// a novel of the library is dimmed under Mihon's in-library badge.
package com.novelrealm.mobile.feature.explore.novelgrid

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novel.asNovelCover
import com.novelrealm.mobile.core.designsystem.badge.Badge
import com.novelrealm.mobile.core.designsystem.badge.BadgeGroup
import com.novelrealm.mobile.core.designsystem.grid.ComfortableGridItem
import com.novelrealm.mobile.core.designsystem.grid.CompactGridItem
import com.novelrealm.mobile.core.designsystem.grid.CoverBadges
import com.novelrealm.mobile.core.designsystem.grid.GridArtwork
import com.novelrealm.mobile.core.designsystem.grid.GridSelection
import com.novelrealm.mobile.core.ui.catalogcover.CoverListRow
import com.novelrealm.mobile.core.ui.catalogcover.CoverRowContent
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_BOOK
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_SQUARE
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover

/** Mihon's BrowseFavoriteCoverAlpha: the cover of a novel of the library in a browse. */
private const val IN_LIBRARY_ALPHA = 0.34f

/**
 * A novel of a site in one of the display modes, from its row; a tap opens it, and a long press does what [selection]
 * holds.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SourceCover(novel: Novel, look: SourceCoverLook, selection: GridSelection,
    modifier: Modifier = Modifier) {
    val square = look.layout == BrowseLayout.List
    val frame = CoverFrame(if (square) COVER_RATIO_SQUARE else COVER_RATIO_BOOK, MaterialTheme.shapes.extraSmall,
        artworkKey = novel.url)
    val alpha = if (novel.favorite) IN_LIBRARY_ALPHA else 1f
    val badges = CoverBadges(start = inLibraryBadge.takeIf { novel.favorite })
    val cover = novel.asNovelCover().takeIf { it.url != null || it.customCover != null }

    if (square) {
        val row = CoverRowContent(novel.title, { artwork ->
            NovelCover(cover, null, artwork.alpha(alpha), frame)
        }, titleAlpha = alpha)

        CoverListRow(row, modifier.fillMaxWidth().combinedClickable(onClickLabel = stringResource(R.string.common_open),
            onLongClickLabel = selection.holdLabel, onLongClick = selection.hold, onClick = selection.open)) {
            badges.start?.let { BadgeGroup(content = it) }
        }

        return
    }

    val art = GridArtwork(cover = { NovelCover(cover, null, Modifier.fillMaxSize(), frame) }, title = novel.title,
        alpha = alpha, badges = badges)

    if (look.layout == BrowseLayout.Compact) CompactGridItem(art, selection, modifier)
    else ComfortableGridItem(art, selection, modifier)
}

/** Mihon's InLibraryBadge. */
private val inLibraryBadge: @Composable RowScope.() -> Unit = { Badge(Icons.Outlined.CollectionsBookmark) }

/** How a novel of a site shows: the display mode. */
@Immutable
internal data class SourceCoverLook(val layout: BrowseLayout)
