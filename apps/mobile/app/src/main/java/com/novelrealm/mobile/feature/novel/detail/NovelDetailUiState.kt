package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.client.model.ChapterListViewResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.client.model.NovelResumeResponse
import com.novelrealm.mobile.core.data.source.sheet.NovelSite
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.data.reading.ChapterProgress
import com.novelrealm.mobile.core.data.reading.NovelReadingShown
import com.novelrealm.mobile.core.network.isConnectionFailure
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.ui.download.ChapterDownloadIndication
import com.novelrealm.mobile.feature.novel.chapters.ChapterListSummary
import com.novelrealm.mobile.feature.novel.chapters.ChapterRowUiState
import com.novelrealm.mobile.feature.novel.filter.ChapterListFilter
import com.novelrealm.mobile.feature.novel.filter.ChapterSwipeMode
import com.novelrealm.mobile.feature.novel.filter.ReadFilter
import com.novelrealm.mobile.feature.novel.filter.showView
import com.novelrealm.mobile.feature.novel.order.ChapterListing
import com.novelrealm.mobile.feature.novel.order.ChapterOrderKey
import com.novelrealm.mobile.feature.novel.order.listing
import com.novelrealm.mobile.feature.novel.order.ordered
import com.novelrealm.mobile.feature.novel.order.shown
import com.novelrealm.mobile.feature.novel.resume.ResumeTarget
import com.novelrealm.mobile.feature.novel.resume.resumeTargetOf
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionUiState
import com.novelrealm.mobile.feature.novel.selection.SelectionSummary

internal val REFRESH_FAILED = UiText.Resource(R.string.novel_refresh_failed_message)

data class NovelDetailUiState(
    val novelId: Long,
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val novel: NovelDetailResponse? = null,
    val chapters: List<ChapterResponse> = emptyList(),
    val chaptersFailed: Boolean = false,
    val progress: Map<Long, ChapterProgress> = emptyMap(),
    val favoriteChapterIds: Set<Long> = emptySet(),
    val swipes: ChapterSwipeMode = ChapterSwipeMode.STANDARD,
    val selection: ChapterSelectionUiState = ChapterSelectionUiState(),
    val filter: ChapterListFilter = ChapterListFilter(),
    /** As Mihon's default, and as the page of a novel on its site: the newest chapters first. */
    val ascending: Boolean = false,
    val searchOpen: Boolean = false,
    val isRefreshing: Boolean = false,
    val listError: UiText? = null,
    val filtersOpen: Boolean = false,
    val viewSaving: Boolean = false,
    val viewError: UiText? = null,
    val connectionFailed: Boolean = false,
    val resume: NovelResumeResponse? = null,
    val savedView: ChapterListViewResponse? = null,
    /** The ordered chapters the ViewModel keeps until their key changes; see [orderedChapters]. */
    val listing: ChapterListing = ChapterListing(),
    val chapterTitlePattern: String = "%s",
    /** The site the header names, and the source its genres are searched in and its WebView opens. */
    val site: NovelSite? = null,
) {
    val orderKey: ChapterOrderKey
        get() = ChapterOrderKey(chapters, filter, ascending, progress.takeIf { filter.read != ReadFilter.ALL },
            favoriteChapterIds.takeIf { filter.bookmarkedOnly }, chapterTitlePattern)

    val shownChapters: List<ChapterResponse> get() = orderKey.shown()

    /**
     * The kept list while it was ordered for the current key, as the ViewModel's states are; ordered again otherwise.
     */
    val orderedChapters: List<ChapterResponse>
        get() {
            val key = orderKey

            return listing.chapters.takeIf { listing.key == key } ?: key.ordered()
        }

    /** The first load shows the novel before its chapters arrive, under the refresh indicator. */
    val awaitingChapters: Boolean get() = isRefreshing && chapters.isEmpty() && !chaptersFailed

    val resumeTarget: ResumeTarget? get() = resumeTargetOf(chapters, resume)

    val resumeChapter: ChapterResponse? get() = resumeTarget?.chapter

    val hasReadAllChapters: Boolean get() = resume?.let { it.totalChapters > 0 && it.readChapters == it.totalChapters }
        ?: false

    val selectionSummary: SelectionSummary
        get() {
            val selected = selection.selectedIds

            return SelectionSummary(
                count = selection.count,
                anyUnread = selected.any { !isRead(it) },
                anyRead = selected.any { isRead(it) },
                anyBookmarked = selected.any { it in favoriteChapterIds },
                allBookmarked = selected.all { it in favoriteChapterIds },
            )
        }

    fun listSummary(shownCount: Int): ChapterListSummary = ChapterListSummary(
        shown = shownCount,
        total = chapters.size,
        filtered = filter.isActive,
        ascending = ascending,
        failed = chaptersFailed,
    )

    fun rowOf(chapter: ChapterResponse, dateLabel: String? = null,
        download: ChapterDownloadIndication? = null): ChapterRowUiState = ChapterRowUiState(
        chapter = chapter,
        progress = progress[chapter.id],
        numberOnly = filter.numberOnly,
        swipes = swipes,
        bookmarked = chapter.id in favoriteChapterIds,
        selected = chapter.id in selection.selectedIds,
        selectionActive = selection.isActive,
        dateLabel = dateLabel,
        download = download,
    )

    fun isRead(chapterId: Long): Boolean = progress[chapterId]?.read == true

    fun numbersOf(chapterIds: List<Long>): List<Int> {
        val wanted = chapterIds.toSet()

        return chapters.filter { it.id in wanted }.map { it.chapterNumber }
    }
}

/** Orders the chapters again only when their key changed, so a bookmark or a selection keeps the same list. */
internal fun NovelDetailUiState.reordered(): NovelDetailUiState {
    val key = orderKey

    return if (listing.key == key) this else copy(listing = key.listing())
}

/** The page as it was last shown in the session, drawn at once while the server is asked again. */
internal fun NovelDetailUiState.shownAgain(novel: NovelDetailResponse, chapters: List<ChapterResponse>,
    reading: NovelReadingShown): NovelDetailUiState {
    val shown = copy(isLoading = false, isRefreshing = true, novel = novel, chapters = chapters,
        progress = reading.progress, favoriteChapterIds = reading.bookmarks, resume = reading.resume)

    return reading.view?.let(shown::showView) ?: shown
}

internal fun NovelDetailUiState.readingShown(): NovelReadingShown =
    NovelReadingShown(progress, favoriteChapterIds, resume, savedView)

internal fun NovelDetailUiState.withChapters(fetched: List<ChapterResponse>?): NovelDetailUiState =
    if (fetched == null) copy(chaptersFailed = true) else copy(chapters = fetched, chaptersFailed = false)

internal fun NovelDetailUiState.after(action: NovelDetailAction): NovelDetailUiState = when (action) {
    is NovelDetailAction.ChapterTitlePattern -> copy(chapterTitlePattern = action.pattern).withFilter(filter)
    is NovelDetailAction.ChangeFilter -> withFilter(action.filter)
    is NovelDetailAction.ShowSearch -> if (action.open) {
        copy(searchOpen = true)
    } else {
        withFilter(filter.copy(query = "")).copy(searchOpen = false)
    }

    is NovelDetailAction.ChangeSelection -> copy(selection = selection.after(action.change, orderedChapters))
    NovelDetailAction.DismissListError -> copy(listError = null)
    else -> this
}

private fun NovelDetailUiState.withFilter(filter: ChapterListFilter): NovelDetailUiState {
    val filtered = copy(filter = filter)
    val shownIds = filtered.shownChapters.map { it.id }.toSet()

    return filtered.copy(selection = selection.keepingOnly(shownIds))
}

internal fun NovelDetailUiState.afterNovelLoad(detail: ApiResult<NovelDetailResponse>, chapters: List<ChapterResponse>?,
    refresh: Boolean): NovelDetailUiState {
    val updated = copy(
        isLoading = false,
        isRefreshing = false,
        novel = detail.dataOrNull() ?: novel,
        connectionFailed = (detail as? ApiResult.Error)?.isConnectionFailure == true,
    ).withChapters(chapters)

    if (!refresh) return updated

    val failed = detail is ApiResult.Error || chapters == null

    return updated.copy(listError = REFRESH_FAILED.takeIf { failed })
}

internal fun NovelDetailUiState.showingNovel(detail: ApiResult<NovelDetailResponse>): NovelDetailUiState =
    copy(isLoading = false, isRefreshing = true, novel = detail.dataOrNull() ?: novel, error = null,
        connectionFailed = false)
