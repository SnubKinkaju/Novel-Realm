// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.novel.page

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.scroll.VerticalFastScroller
import com.novelrealm.mobile.core.ui.date.LocalDay
import com.novelrealm.mobile.core.ui.date.rememberLocalDay
import com.novelrealm.mobile.feature.novel.chapters.ChapterListHeader
import com.novelrealm.mobile.feature.novel.chapters.ChapterListContent
import com.novelrealm.mobile.feature.novel.chapters.chapterListSection
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.download.indicationOf
import com.novelrealm.mobile.feature.novel.header.NovelActionRow
import com.novelrealm.mobile.feature.novel.header.NovelDescriptionSection
import com.novelrealm.mobile.feature.novel.header.NovelHeader
import com.novelrealm.mobile.feature.novel.header.facts

@Composable
internal fun NovelPageBody(data: NovelPageData, list: LazyListState, padding: PaddingValues,
    onAction: (NovelDetailAction) -> Unit) {
    val direction = LocalLayoutDirection.current
    val edges = Modifier.fillMaxSize().padding(start = padding.calculateStartPadding(direction),
        end = padding.calculateEndPadding(direction))
    val body = NovelBody(data, list, padding, onAction)

    // Only the two panes of a tablet need the width; a phone's page is not composed again inside its measure.
    if (usesTwoNovelPanes()) {
        BoxWithConstraints(edges) { NovelPanes(body, infoWidth = (maxWidth / 2).coerceAtMost(450.dp)) }
    } else {
        Row(edges) { ChapterPane(body, embeddedHeader = !data.page.searchOpen) }
    }
}

/** What both layouts of the page show. */
private class NovelBody(val data: NovelPageData, val list: LazyListState, val padding: PaddingValues,
    val onAction: (NovelDetailAction) -> Unit)

@Composable
private fun NovelPanes(body: NovelBody, infoWidth: Dp) {
    val showInfo = !body.data.page.searchOpen

    Row(Modifier.fillMaxSize()) {
        if (showInfo) {
            LazyColumn(Modifier.width(infoWidth),
                contentPadding = PaddingValues(bottom = body.padding.calculateBottomPadding())) {
                novelInformation(body.data, body.padding.calculateTopPadding(), wide = true, body.onAction)
            }
        }

        ChapterPane(body, embeddedHeader = false)
    }
}

@Composable
private fun RowScope.ChapterPane(body: NovelBody, embeddedHeader: Boolean) {
    val day = rememberLocalDay()
    val top = body.padding.calculateTopPadding()
    val chapterTop = if (embeddedHeader) 0.dp else top

    VerticalFastScroller(body.list, Modifier.weight(1f), topContentPadding = top) {
        LazyColumn(Modifier.fillMaxSize(), state = body.list, contentPadding = PaddingValues(top = chapterTop,
            bottom = body.padding.calculateBottomPadding())) {
            chapterItems(body.data, day, top.takeIf { embeddedHeader }, body.onAction)
        }
    }
}

private fun LazyListScope.novelInformation(data: NovelPageData, top: Dp, wide: Boolean,
    onAction: (NovelDetailAction) -> Unit) {
    val novel = data.page.novel ?: return
    val search = data.navigation.onSearch
    item("novel") { NovelHeader(novel.facts(data.page.site), top, { search(it, null) }, wide = wide) }

    // Until the library answers, the heart cannot say whether the novel is in it, so it waits disabled.
    val library = data.library.takeIf { it.loaded } ?: data.library.copy(busy = true)
    item("actions") { NovelActionRow(novel, library, webView = data.page.site?.webUrl != null, onAction) }
    item("description") {
        NovelDescriptionSection(novel, initiallyExpanded = wide) {
            onAction(NovelDetailAction.SearchGenre(it.name, it.id))
        }
    }
}

private fun LazyListScope.chapterItems(data: NovelPageData, day: LocalDay, metadataInset: Dp?,
    onAction: (NovelDetailAction) -> Unit) {
    val page = data.page
    val chapters = data.chapters
    metadataInset?.let { novelInformation(data, it, wide = false, onAction) }

    if (page.awaitingChapters) return

    item("chapter-count") {
        ChapterListHeader(chapters.size, !page.selection.isActive) { onAction(NovelDetailAction.ShowFilters(true)) }
    }

    chapterListSection(ChapterListContent(chapters, page.listSummary(chapters.size), day) { chapter, label ->
        page.rowOf(chapter, label, data.downloads.indicationOf(chapter.id))
    }, onAction)
}
