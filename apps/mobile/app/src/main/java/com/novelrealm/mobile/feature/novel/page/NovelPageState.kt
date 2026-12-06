package com.novelrealm.mobile.feature.novel.page

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.detail.NovelDetailUiState
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Stable
internal class NovelPageState(val list: LazyListState) {
    private var anchor: LongArray? = null

    /** Pixels of the list hidden under the top bar, measured by the page. */
    var barInset = 0

    fun backAction(page: NovelDetailUiState): NovelDetailAction = when {
        page.selection.isActive -> NovelDetailAction.ChangeSelection(ChapterSelectionChange.Clear)
        page.searchOpen -> NovelDetailAction.ShowSearch(false)
        else -> NovelDetailAction.Back
    }

    fun restoreList(data: NovelPageData) {
        val page = data.page

        if (page.isLoading || page.awaitingChapters || page.filter.isActive) return

        if (page.searchOpen || page.filtersOpen) return
        anchor?.let { list.restoreChapterPosition(it, data.chapters) }
        anchor = null
    }

    /** A new search query shows its first match, as Mihon's list does when it is filtered. */
    fun dispatch(action: NovelDetailAction, data: NovelPageData, send: (NovelDetailAction) -> Unit) {
        val page = data.page
        val entering = action == NovelDetailAction.ShowFilters(true) ||
            action == NovelDetailAction.ShowSearch(true)

        if (entering && !page.filter.isActive && anchor == null) {
            anchor = list.chapterPosition(data.chapters.size)
        }

        if (action is NovelDetailAction.ChangeFilter && page.searchOpen && action.filter.query != page.filter.query) {
            list.requestScrollToItem(0)
        }

        send(if (action == NovelDetailAction.Back) backAction(page) else action)
    }

    /** Null when the filters hide the chapter to resume; [glide] is false under reduced motion. */
    fun locator(chapter: ChapterResponse, chapters: List<ChapterResponse>, scope: CoroutineScope,
        glide: Boolean): (() -> Unit)? {
        val index = chapters.indexOfFirst { it.id == chapter.id }

        return if (index >= 0) ({
            scope.launch { list.locateChapter(index, chapters.size, barInset, glide) }
        }) else null
    }

    companion object {
        fun saver(list: LazyListState) = listSaver<NovelPageState, LongArray>(
            save = { listOfNotNull(it.anchor) }, restore = { NovelPageState(list).apply { anchor = it.firstOrNull() } })
    }
}

@Composable
internal fun rememberNovelPageState(id: Long): NovelPageState {
    val list = rememberLazyListState()

    return rememberSaveable(id, saver = NovelPageState.saver(list)) { NovelPageState(list) }
}
