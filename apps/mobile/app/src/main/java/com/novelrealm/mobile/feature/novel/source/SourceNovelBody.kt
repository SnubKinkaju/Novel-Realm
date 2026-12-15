// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/manga/MangaScreen.kt
// (MangaScreenSmallImpl, sharedChapterItems).
// Modified for Novel Realm: the header, the actions and the description of the novel page, the description open as
// Mihon opens it for a manga of a source; the library, the rating and the chapters, opened or swiped, ask the server
// to keep the novel first, and the chapters show no read or downloaded state.
package com.novelrealm.mobile.feature.novel.source

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.source.novel.SChapter
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeCommand
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeRow
import com.novelrealm.mobile.core.designsystem.gesture.NrSwipeSpec
import com.novelrealm.mobile.core.designsystem.paging.NrLoadingFooter
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreen
import com.novelrealm.mobile.core.designsystem.placeholder.EmptyScreenCommand
import com.novelrealm.mobile.core.designsystem.row.NrListRow
import com.novelrealm.mobile.core.designsystem.row.NrRowSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.date.LocalDay
import com.novelrealm.mobile.core.ui.date.relativeDayLabel
import com.novelrealm.mobile.core.ui.siteerror.siteErrorText
import com.novelrealm.mobile.feature.novel.chapters.ChapterListHeader
import com.novelrealm.mobile.feature.novel.filter.ChapterSwipeMode
import com.novelrealm.mobile.feature.novel.header.NovelAbout
import com.novelrealm.mobile.feature.novel.header.NovelActionRow
import com.novelrealm.mobile.feature.novel.header.NovelActions
import com.novelrealm.mobile.feature.novel.header.NovelDescriptionSection
import com.novelrealm.mobile.feature.novel.header.NovelFacts
import com.novelrealm.mobile.feature.novel.header.NovelHeader
import com.novelrealm.mobile.feature.novel.header.SourceLine
import com.novelrealm.mobile.feature.novel.header.libraryHeart
import java.time.Instant

private val MESSAGE_HEIGHT = 240.dp

/** As the rows of the server's page. */
private val SWIPE_DISTANCE = NrSize.row

/** Where the page sits: the [day] its rows date from, and the [top] of the bar its header reaches under. */
internal data class SourceNovelFrame(val day: LocalDay, val top: Dp)

/** Mihon's page of a manga, from the site: the header, the actions, the description and genres, the chapters. */
internal fun LazyListScope.sourceNovelItems(state: SourceNovelUiState, frame: SourceNovelFrame,
    navigation: SourceNovelNavigation, onAction: (SourceNovelAction) -> Unit) {
    val novel = state.novel

    item("header", contentType = "header") {
        NovelHeader(novel.facts(state.coverHeaders, state.sourceName), frame.top, navigation.onGlobalSearch)
    }

    item("actions", contentType = "actions") { SourceNovelActions(state, navigation, onAction) }

    val detailsError = state.detailsError

    when {
        state.detailsLoading -> item("details-loading", contentType = "loading") { NrLoadingFooter() }
        detailsError != null -> item("details-error", contentType = "message") {
            SiteFailureMessage(detailsError, state, navigation, onAction)
        }
        else -> item("description", contentType = "description") {
            NovelDescriptionSection(NovelAbout(novel.url, novel.description.orEmpty(), novel.genres),
                initiallyExpanded = true, search = navigation.onGenre)
        }
    }

    // As Mihon, no count of chapters until the site gave them, rather than a count of none.
    if (!state.chaptersLoading) {
        item("chapter-count", contentType = "count") { ChapterListHeader(state.chapters.size, enabled = false) {} }
    }

    chapterItems(state, frame.day, navigation, onAction)
}

private fun SNovel.facts(coverHeaders: Map<String, String>, sourceName: String?) = NovelFacts(url, title,
    author.orEmpty(), status.novelStatus(), thumbnailUrl, coverHeaders, sourceName?.let { SourceLine(it) })

/** The row of the server's page; a novel not in the library yet, it adds the novel or rates it once reported. */
@Composable
private fun SourceNovelActions(state: SourceNovelUiState, navigation: SourceNovelNavigation,
    onAction: (SourceNovelAction) -> Unit) {
    val heart = libraryHeart(inLibrary = false, enabled = state.reportable)

    NovelActionRow(NovelActions(heart, { onAction(SourceNovelAction.AddToLibrary) },
        stringResource(R.string.novel_rate_label), { onAction(SourceNovelAction.Rate) }, state.reportable,
        state.webUrl?.let { url -> { navigation.onOpenWebView(url, state.novel.title) } }))
}

/** The rows share the [day] of the page, which follows the clock and the zone for all of them, as Mihon's rows do. */
private fun LazyListScope.chapterItems(state: SourceNovelUiState, day: LocalDay, navigation: SourceNovelNavigation,
    onAction: (SourceNovelAction) -> Unit) {
    val error = state.chaptersError

    when {
        state.chaptersLoading -> item("chapters-loading", contentType = "loading") { NrLoadingFooter() }
        error != null -> item("chapters-error", contentType = "message") {
            SiteFailureMessage(error, state, navigation, onAction)
        }
        state.chapters.isEmpty() -> item("chapters-empty", contentType = "message") {
            ChaptersMessage(stringResource(R.string.novel_chapters_empty), emptyList())
        }
        else -> itemsIndexed(state.chapters, key = { index, chapter -> "$index:${chapter.url}" },
            contentType = { _, _ -> "chapter" }) { _, chapter ->
            SourceChapterRow(chapter, day, state.swipes.takeIf { state.reportable }, onAction)
        }
    }
}

/** Why the site gave no details or no chapters, with a retry, and the WebView where the member may get past it. */
@Composable
private fun SiteFailureMessage(error: Throwable, state: SourceNovelUiState, navigation: SourceNovelNavigation,
    onAction: (SourceNovelAction) -> Unit) {
    ChaptersMessage(siteErrorText(error).resolve(), listOfNotNull(
        EmptyScreenCommand(stringResource(R.string.common_retry), Icons.Outlined.Refresh) {
            onAction(SourceNovelAction.Retry)
        },
        state.webUrl?.let { url ->
            EmptyScreenCommand(stringResource(R.string.explore_open_webview_label), Icons.Outlined.Public) {
                navigation.onOpenWebView(url, state.novel.title)
            }
        },
    ))
}

@Composable
private fun ChaptersMessage(message: String, actions: List<EmptyScreenCommand>) {
    EmptyScreen(message, Modifier.fillMaxWidth().height(MESSAGE_HEIGHT), actions)
}

/** Mihon's chapter row, its swipes those of the server's page, [swipes] null while the page cannot report. */
@Composable
private fun SourceChapterRow(chapter: SChapter, day: LocalDay, swipes: ChapterSwipeMode?,
    onAction: (SourceNovelAction) -> Unit) {
    val date = remember(chapter.dateUpload, day) {
        chapter.dateUpload.takeIf { it > 0 }?.let { relativeDayLabel(Instant.ofEpochMilli(it), day) }
    }?.resolve()

    val row = @Composable {
        NrListRow(NrRowSpec(chapter.name, supporting = date, onClick = {
            onAction(SourceNovelAction.OpenChapter(chapter.url))
        }))
    }

    if (swipes == null || swipes == ChapterSwipeMode.DISABLED) {
        row()

        return
    }

    val read = NrSwipeCommand(stringResource(R.string.novel_chapter_mark_read_label), Icons.Outlined.Check) {
        onAction(SourceNovelAction.MarkChapter(chapter.url, bookmark = false))
    }

    val bookmark = NrSwipeCommand(stringResource(R.string.novel_chapter_add_bookmark_label),
        Icons.Outlined.BookmarkAdd) { onAction(SourceNovelAction.MarkChapter(chapter.url, bookmark = true)) }
    val reversed = swipes == ChapterSwipeMode.REVERSED

    NrSwipeRow(NrSwipeSpec(chapter.url, if (reversed) bookmark else read, if (reversed) read else bookmark,
        activationDistance = SWIPE_DISTANCE)) { row() }
}
