// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaViewModel.kt.
// Modified for Novel Realm: split as the plan's porting limits ask, its fetches, marks, downloads, heart, selection and
// chapter settings in their own classes; the header and the list two flows, each emitting only when it changed; the
// first state read before the route opens, the list held still during the open animation, and the heart drawn before
// its write; the removal undone from its notice, the question of the downloads following it.
package com.novelrealm.mobile.feature.novel.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.chapter.Chapter
import com.novelrealm.mobile.core.data.link.NovelLink
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novelpage.ChapterMarkRepository
import com.novelrealm.mobile.core.data.novelpage.NovelEditRepository
import com.novelrealm.mobile.core.data.novelpage.NovelPageRepository
import com.novelrealm.mobile.core.data.novelpage.NovelRefreshRepository
import com.novelrealm.mobile.core.data.novelpage.NovelSiteFacts
import com.novelrealm.mobile.core.database.driver.SubscriberGate
import com.novelrealm.mobile.core.database.trace.TraceSection
import com.novelrealm.mobile.core.database.trace.tracedUntilFirst
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.preference.library.LibraryPreferences.ChapterSwipe
import com.novelrealm.mobile.core.ui.backstack.toRoute
import com.novelrealm.mobile.core.ui.opening.RoutePreparation
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.feature.novel.chapteractions.NovelChapterActions
import com.novelrealm.mobile.feature.novel.chapterfilter.NovelChapterFilters
import com.novelrealm.mobile.feature.novel.chapters.NovelChapterList
import com.novelrealm.mobile.feature.novel.download.NovelDownloadActions
import com.novelrealm.mobile.feature.novel.favorite.FavoriteEvents
import com.novelrealm.mobile.feature.novel.favorite.NovelFavoriteActions
import com.novelrealm.mobile.feature.novel.favorite.RemovedNovel
import com.novelrealm.mobile.feature.novel.favorite.shownInLibrary
import com.novelrealm.mobile.feature.novel.header.NovelFiguresLine
import com.novelrealm.mobile.feature.novel.header.NovelSiteLine
import com.novelrealm.mobile.feature.novel.opening.NovelHead
import com.novelrealm.mobile.feature.novel.opening.NovelOpening
import com.novelrealm.mobile.feature.novel.opening.NovelRows
import com.novelrealm.mobile.feature.novel.opening.openedNovel
import com.novelrealm.mobile.feature.novel.opening.rows
import com.novelrealm.mobile.feature.novel.opening.settledWhileOpening
import com.novelrealm.mobile.feature.novel.opening.shownChapterIds
import com.novelrealm.mobile.feature.novel.refresh.NovelRefresh
import com.novelrealm.mobile.feature.novel.refresh.RefreshFailure
import com.novelrealm.mobile.feature.novel.refresh.RefreshStatus
import com.novelrealm.mobile.feature.novel.refresh.RefreshTarget
import com.novelrealm.mobile.feature.novel.selection.NovelSelection
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus

/**
 * The page's own state beside the rows: the site once resolved, the dialog, the notices, the last removal, and the
 * heart as the member just set it until the row says so.
 */
private data class NovelLocal(
    val site: NovelSiteFacts? = null,
    val dialog: NovelDialog? = null,
    val notices: List<NrNotice> = emptyList(),
    val removed: RemovedNovel? = null,
    val favorite: Boolean? = null,
)

/**
 * Mihon's page of a manga for a novel of the phone's database: drawn from its rows as soon as they are read, filled by
 * its site and the server in the background, every mark one local write.
 */
class NovelViewModel(
    saved: SavedStateHandle,
    private val page: NovelPageRepository,
    private val edits: NovelEditRepository,
    marks: ChapterMarkRepository,
    refreshes: NovelRefreshRepository,
) : ViewModel() {

    private val route = saved.toRoute<NovelRoute>()
    private val opening = RoutePreparation.take(route) as? NovelOpening
    private val gate = SubscriberGate()
    private val scope = viewModelScope + gate
    private val local = MutableStateFlow(NovelLocal(site = opening?.head?.site))
    private val selection = NovelSelection()
    private val chapters = NovelChapterActions(marks, viewModelScope)
    private val downloads = NovelDownloadActions({ marks.downloads }, viewModelScope)
    private val filters = NovelChapterFilters(marks, viewModelScope)
    private val refresh = NovelRefresh(refreshes, viewModelScope, { page.shownChapterIds(it) }, ::onFailure)
    private val favorites = NovelFavoriteActions(edits, page, viewModelScope, FavoriteEvents(
        onAskCategories = { show(NovelDialog.Categories(it)) },
        onDuplicates = { show(NovelDialog.Duplicates(it)) },
        onRemoved = ::onRemoved,
        onShown = { shown -> local.update { it.copy(favorite = shown) } },
    ))

    private val novel = page.openedNovel(route.novelId, marks).onEach(favorites::follow)
        .shareIn(scope, gate.whileSubscribed(STOP_TIMEOUT), replay = 1)

    private val head = combine(novel, page.link(route.novelId), local) { row, link, state ->
        NovelHead(row, link, state.site)
    }.distinctUntilChanged()

    // The list is read again only when the rows, the novel's chapter settings, the swipes or the downloads change,
    // holds still while the page opens, and grows while the site lists them as their hold tells.
    private val rows = page.rows(novel.distinctUntilChanged { old, new -> old.chapterFlags == new.chapterFlags },
        route.novelId, marks.downloads, refresh.state.map { it.hold }.distinctUntilChanged())
        .flowOn(page.worker).distinctUntilChanged()
        .settledWhileOpening(OPEN_SETTLE) { it.list.chapters.isEmpty() }

    val uiState: StateFlow<NovelUiState> = combine(head, rows, selection.ids, refresh.state, local) {
            header, list, selected, fetches, state ->
        stateOf(header, list, PageExtras(selected, fetches, state, route.fromSource))
    }.tracedUntilFirst(TraceSection.NovelFirst) { it.listLoaded }
        .stateIn(scope, gate.whileSubscribed(STOP_TIMEOUT), opening?.let {
            stateOf(it.head, it.rows, PageExtras(fromSource = route.fromSource))
        } ?: NovelUiState(fromSource = route.fromSource))

    init {
        viewModelScope.launch { open() }
    }

    fun onAction(action: NovelAction) {
        val shown = uiState.value
        val row = shown.novel ?: return

        when (action) {
            NovelAction.Favorite -> favorites.tap(row)
            NovelAction.AddDespiteDuplicates -> favorites.toggle(row, checkDuplicate = false).also { show(null) }
            NovelAction.EditCategories -> favorites.editCategories(row)
            is NovelAction.SetCategories -> favorites.setCategories(row, action.categoryIds).also { show(null) }
            NovelAction.Refresh -> viewModelScope.launch { target(row)?.let(refresh::refresh) }
            NovelAction.Retry -> viewModelScope.launch { target(row)?.let(refresh::retry) }
            is NovelAction.SetFetchInterval -> viewModelScope.launch { edits.setFetchInterval(row, action.days) }
            is NovelAction.ShowDialog -> show(action.dialog)
            is NovelAction.NoticeDone -> noticeDone(action)
            else -> onChapterAction(action, shown, row)
        }
    }

    private fun onChapterAction(action: NovelAction, shown: NovelUiState, row: Novel) {
        val list = shown.list.chapters
        val selected = list.filter { it.id in shown.selection }
        val states = shown.list.downloadStates

        when (action) {
            is NovelAction.Swipe -> if (action.swipe == ChapterSwipe.Download) {
                downloads.swipe(action.chapter, states[action.chapter.id])
            } else {
                chapters.swipe(action.chapter, action.swipe)
            }
            is NovelAction.DownloadChapter -> downloads.tap(action.chapter, action.tap, states[action.chapter.id])
            is NovelAction.DownloadNext -> downloads.downloadNext(row, shown.list, action.amount, action.custom)
            is NovelAction.ChangeChapters -> filters.change(row, action.change)
            is NovelAction.SetChapterDefaults -> filters.setAsDefault(row, action.applyToLibrary)
            NovelAction.ResetChapterSettings -> filters.resetToDefault(row)
            is NovelAction.Select -> selection.toggle(list, action.change)
            is NovelAction.SelectAll -> selection.all(list, action.select)
            NovelAction.InvertSelection -> selection.invert(list)
            else -> onSelectedAction(action, shown.list, selected, row)
        }
    }

    /** The commands of the selection bar, each of which ends the selection. */
    private fun onSelectedAction(action: NovelAction, list: NovelChapterList, selected: List<Chapter>, row: Novel) {
        when (action) {
            is NovelAction.MarkSelectedRead -> chapters.markRead(selected, action.read)
            is NovelAction.BookmarkSelected -> chapters.bookmark(selected, action.bookmarked)
            NovelAction.MarkPreviousRead -> selected.singleOrNull()
                ?.let { chapters.markPreviousRead(list.chapters, it, row.sortDescending()) }
            NovelAction.DownloadSelected -> downloads.download(row, selected, list)
            NovelAction.DeleteSelected -> downloads.delete(row, selected)
            else -> return
        }

        selection.clear()
    }

    override fun onCleared() {
        edits.markClosed(route.novelId)
    }

    /** Mihon's first collect: the site resolved, then what the phone lacks fetched. */
    private suspend fun open() {
        val first = novel.first()
        val facts = local.value.site ?: page.site(first)

        local.update { it.copy(site = facts) }
        refresh.open(RefreshTarget(first, facts.site, page.link(route.novelId).first()))
    }

    private suspend fun target(row: Novel): RefreshTarget? {
        val site = local.value.site ?: return null

        return RefreshTarget(row, site.site, page.link(route.novelId).first())
    }

    private fun show(dialog: NovelDialog?) = local.update { it.copy(dialog = dialog) }

    private fun onFailure(failure: RefreshFailure) {
        val message = when (failure) {
            RefreshFailure.SITE -> R.string.novel_refresh_failed_message
            RefreshFailure.NO_CHAPTERS -> R.string.novel_no_chapters_message
        }

        notify(NrNotice("refresh-${failure.name}", UiText.Resource(message)))
    }

    private fun onRemoved(removed: RemovedNovel) {
        val notice = NrNotice(REMOVED_NOTICE, UiText.Resource(R.string.novel_removed_from_library_message),
            UiText.Resource(R.string.common_undo))

        local.update { state ->
            state.copy(removed = removed,
                notices = state.notices.filterNot { it.id == notice.id || it.id == DELETE_NOTICE })
        }

        notify(notice)

        // Mihon asks once the novel left the library whether its downloads go too
        if (downloads.hasDownloads(removed.novel)) {
            notify(NrNotice(DELETE_NOTICE, UiText.Resource(R.string.novel_delete_downloads_message),
                UiText.Resource(R.string.common_delete)))
        }
    }

    private fun noticeDone(done: NovelAction.NoticeDone) {
        val removed = local.value.removed
        val performed = done.result == NrNoticeResult.Performed

        if (removed != null && performed && done.id == REMOVED_NOTICE) favorites.undo(removed)

        if (removed != null && performed && done.id == DELETE_NOTICE) downloads.deleteAll(removed.novel)

        local.update { state -> state.copy(notices = state.notices.filterNot { it.id == done.id }) }
    }

    private fun notify(notice: NrNotice) = local.update { it.copy(notices = it.notices + notice) }

    companion object {
        private val STOP_TIMEOUT = 5.seconds

        /** The open animation, during which the rows drawn are not laid out again. */
        private val OPEN_SETTLE = 300.milliseconds
        private const val REMOVED_NOTICE = "novel-removed"
        private const val DELETE_NOTICE = "novel-delete-downloads"

        val Factory = viewModelFactory {
            initializer {
                val pages = appContainer().novelPages

                NovelViewModel(createSavedStateHandle(), pages.page, pages.edits, pages.marks, pages.refresh)
            }
        }
    }
}

/**
 * What the page shows beside its header and rows: the selection, the site's fetches, its own state, and whether it was
 * opened from a source.
 */
private class PageExtras(
    val selection: Set<Long> = emptySet(),
    val refresh: RefreshStatus = RefreshStatus(),
    val local: NovelLocal = NovelLocal(),
    val fromSource: Boolean = false,
)

private fun stateOf(head: NovelHead, rows: NovelRows, extras: PageExtras): NovelUiState {
    val state = extras.local
    val novel = state.favorite?.let(head.novel::shownInLibrary) ?: head.novel

    return NovelUiState(novel, head.site?.line(novel), head.link?.figuresLine(), rows.list, listLoaded = true,
        rows.swipes, extras.selection, extras.refresh, state.dialog, state.notices, extras.fromSource)
}

private fun NovelSiteFacts.line(novel: Novel) =
    NovelSiteLine(novel.source, site.name, site.stub, webUrl)

private fun NovelLink.figuresLine(): NovelFiguresLine? {
    val serverId = serverNovelId ?: return null

    return NovelFiguresLine(serverId, figures?.rating, figures?.ratingCount)
}
