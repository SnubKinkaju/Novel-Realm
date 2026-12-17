// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/library/components/
// LibraryCompactGrid.kt, LibraryComfortableGrid.kt, LibraryList.kt and LibraryBadges.kt.
// Modified for Novel Realm: manga renamed novel; one item for the four display modes, drawn by the kit's grid items
// and the list row of the covers; no local badge.
@file:OptIn(ExperimentalFoundationApi::class)

package com.novelrealm.mobile.feature.library.grid

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.badge.Badge
import com.novelrealm.mobile.core.designsystem.badge.BadgeGroup
import com.novelrealm.mobile.core.designsystem.color.NrPigment
import com.novelrealm.mobile.core.designsystem.grid.ComfortableGridItem
import com.novelrealm.mobile.core.designsystem.grid.CompactGridItem
import com.novelrealm.mobile.core.designsystem.grid.ContinueReadingButton
import com.novelrealm.mobile.core.designsystem.grid.ContinueSize
import com.novelrealm.mobile.core.designsystem.grid.CoverBadges
import com.novelrealm.mobile.core.designsystem.grid.GridArtwork
import com.novelrealm.mobile.core.designsystem.grid.GridSelection
import com.novelrealm.mobile.core.data.novel.asNovelCover
import com.novelrealm.mobile.core.data.novel.fetchable
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.preference.library.LibraryDisplayMode
import com.novelrealm.mobile.core.ui.catalogcover.CoverListRow
import com.novelrealm.mobile.core.ui.catalogcover.CoverRowContent
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_BOOK
import com.novelrealm.mobile.core.ui.novel.COVER_RATIO_SQUARE
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover
import com.novelrealm.mobile.feature.library.pipeline.LibraryItem
import com.novelrealm.mobile.feature.library.resume.coverPlayLabel

/** How one cover draws: in which display mode, whether it is selected, and whether its resume button shows. */
@Immutable
internal data class LibraryCoverLook(val mode: LibraryDisplayMode, val selected: Boolean, val resume: Boolean)

/** What a tap, a long press and the resume button of one cover do. */
internal data class LibraryCoverActions(val click: () -> Unit, val hold: () -> Unit, val resume: () -> Unit)

@Composable
internal fun LibraryCover(item: LibraryItem, look: LibraryCoverLook, actions: LibraryCoverActions,
    modifier: Modifier = Modifier) {
    val novel = item.libraryNovel.novel
    val resume = actions.resume.takeIf { look.resume && item.unreadCount > 0 }
    val resumeLabel = coverPlayLabel(novel.title).resolve()
    val describe = modifier.semantics { selected = look.selected }

    if (look.mode == LibraryDisplayMode.List) {
        CoverRow(item, look, actions, describe)

        return
    }

    val artwork = GridArtwork(
        cover = { Artwork(item, COVER_RATIO_BOOK, Modifier.fillMaxSize()) },
        title = novel.title.takeUnless { look.mode == LibraryDisplayMode.CoverOnlyGrid },
        badges = CoverBadges(start = { StartBadges(item) }, end = { LanguageBadge(item) }),
        resume = resume,
        resumeLabel = resumeLabel,
    )

    val selection = GridSelection(look.selected, actions.click, actions.hold)

    if (look.mode == LibraryDisplayMode.ComfortableGrid) ComfortableGridItem(artwork, selection, describe)
    else CompactGridItem(artwork, selection, describe)
}

@Composable
private fun CoverRow(item: LibraryItem, look: LibraryCoverLook, actions: LibraryCoverActions,
    modifier: Modifier = Modifier) {
    val color = if (look.selected) MaterialTheme.colorScheme.secondaryContainer else NrPigment.transparent
    val content = CoverRowContent(item.libraryNovel.novel.title, { artwork ->
        Artwork(item, COVER_RATIO_SQUARE, artwork)
    })

    CoverListRow(content, modifier.background(color).combinedClickable(onClick = actions.click,
        onClickLabel = stringResource(R.string.common_open), onLongClick = actions.hold)) {
        BadgeGroup {
            StartBadges(item)
            LanguageBadge(item)
        }

        if (look.resume && item.unreadCount > 0) ListResume(item, actions)
    }
}

@Composable
private fun ListResume(item: LibraryItem, actions: LibraryCoverActions) {
    Box(Modifier.padding(start = NrSpace.sm)) {
        ContinueReadingButton(ContinueSize.Small, actions.resume,
            label = coverPlayLabel(item.libraryNovel.novel.title).resolve())
    }
}

/** Mihon's badges: the downloaded chapters in the tertiary colour, then the unread ones. */
@Composable
private fun RowScope.StartBadges(item: LibraryItem) {
    val badges = item.badges

    if (badges.downloadCount > 0) {
        Badge(badges.downloadCount.toString(), color = MaterialTheme.colorScheme.tertiary,
            textColor = MaterialTheme.colorScheme.onTertiary)
    }

    if (badges.unreadCount > 0) Badge(badges.unreadCount.toString())
}

@Composable
private fun RowScope.LanguageBadge(item: LibraryItem) {
    val language = item.badges.sourceLanguage

    if (language.isNotEmpty()) {
        Badge(language.uppercase(), color = MaterialTheme.colorScheme.tertiary,
            textColor = MaterialTheme.colorScheme.onTertiary)
    }
}

@Composable
private fun Artwork(item: LibraryItem, ratio: Float, modifier: Modifier = Modifier) {
    NovelCover(item.libraryNovel.novel.asNovelCover().fetchable(), null, modifier,
        CoverFrame(ratio, NrShape.tiny, artworkKey = item.id.toString()))
}
