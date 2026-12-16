package com.novelrealm.mobile.feature.reader.comment.paging

import com.novelrealm.client.model.ChapterCommentResponse
import com.novelrealm.client.model.PageResponseChapterCommentResponse
import com.novelrealm.client.model.SourceKind
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.discussion.DiscussionUpdatesRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.ui.comment.thread.toThreadComment
import com.novelrealm.mobile.core.ui.discussion.heldArrivals
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsUiState
import com.novelrealm.mobile.feature.reader.comment.discussion.withNextPage
import com.novelrealm.mobile.feature.reader.live.followDiscussion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** How many threads the chapter shows at first, and at each "see more". */
internal const val COMMENT_PAGE_SIZE = 6

internal class ChapterCommentPages(private val chapterId: Long, private val commentRepository: CommentRepository,
    private val scope: CoroutineScope,
    private val update: ((ChapterCommentsUiState) -> ChapterCommentsUiState) -> Unit) {
    private var nextPage = 0
    private var revision = 0L
    private var refreshAfterSend = false

    fun start(updates: DiscussionUpdatesRepository, watchers: StateFlow<Int>, current: () -> ChapterCommentsUiState) {
        if (chapterId <= 0) {
            update { it.copy(isLoading = false) }

            return
        }

        load()
        scope.followDiscussion(updates.changes(chapterId), SourceKind.CHAPTER_COMMENT, watchers) {
            refreshShown(current())
        }
    }

    fun beginSend() {
        revision++
    }

    fun finishSend(current: ChapterCommentsUiState) {
        if (refreshAfterSend) {
            refreshAfterSend = false
            refreshShown(current)
        }
    }

    /**
     * The first page carries the total of the chapter; a server that sends none is asked for it apart, once the page
     * arrived.
     */
    fun load() {
        update { it.copy(isLoading = true, error = null, endReached = false) }
        nextPage = 0

        val request = revision

        scope.launch {
            when (val result = commentRepository.getComments(chapterId, page = 0, size = COMMENT_PAGE_SIZE)) {
                is ApiResult.Success -> {
                    nextPage = 1
                    update {
                        it.copy(isLoading = false, threads = result.data.content, endReached = result.data.isLastPage)
                    }

                    showTotal(request, result.data.total?.let { ApiResult.Success(it) }
                        ?: commentRepository.getCount(chapterId))
                }

                is ApiResult.Error -> update { it.copy(isLoading = false, error = result.toUiText()) }
            }
        }
    }

    fun loadMore(current: ChapterCommentsUiState) {
        val busy = current.isLoading || current.isLoadingMore || current.isSending

        if (current.endReached || busy) return

        update { it.copy(isLoadingMore = true, actionError = null) }
        scope.launch {
            when (val result = commentRepository.getComments(chapterId, page = nextPage, size = COMMENT_PAGE_SIZE)) {
                is ApiResult.Success -> {
                    nextPage += 1
                    update {
                        it.copy(
                            isLoadingMore = false,
                            threads = it.threads.withNextPage(result.data.content),
                            endReached = result.data.isLastPage,
                        )
                    }
                }

                is ApiResult.Error -> update {
                    it.copy(isLoadingMore = false, actionError = result.toUiText())
                }
            }
        }
    }

    /**
     * Refetches the pages already shown, in place and without a spinner: a comment another reader posts then appears
     * without sending this one back to the first page.
     */
    private fun refreshShown(current: ChapterCommentsUiState) {
        val shownPages = nextPage

        if (current.isSending) {
            refreshAfterSend = true

            return
        }

        if (shownPages == 0 || current.isLoading || current.isLoadingMore) return

        val request = ++revision

        scope.launch {
            val pages = (0 until shownPages).map { page ->
                commentRepository.getComments(chapterId, page, COMMENT_PAGE_SIZE).dataOrNull() ?: return@launch
            }

            // A "see more" that ended meanwhile added a page these do not hold: the next change refetches it too.
            if (nextPage != shownPages || revision != request) return@launch

            mergePages(pages, current)

            val total = pages.first().total

            if (total == null) refreshTotal() else showTotal(request, ApiResult.Success(total))
        }
    }

    private fun mergePages(pages: List<PageResponseChapterCommentResponse>, previous: ChapterCommentsUiState) {
        val end = pages.last().isLastPage
        val fresh = pages.flatMap { it.content }.distinctBy { it.id }.keepingVisibleTail(previous.threads, end)

        update {
            it.copy(
                threads = fresh,
                arrivals = heldArrivals(it.threads.map { row -> row.toThreadComment() },
                    fresh.map { row -> row.toThreadComment() }, it.arrivals),
                endReached = end,
            )
        }
    }

    /** The total counts the replies too, which the loaded threads do not tell. */
    private fun refreshTotal() {
        val request = revision
        scope.launch { showTotal(request, commentRepository.getCount(chapterId)) }
    }

    /** A total asked before a comment was sent is left out: the send changed it. */
    private fun showTotal(request: Long, result: ApiResult<Long>) {
        if (result is ApiResult.Success && revision == request) update { it.copy(total = result.data) }
    }
}

private val PageResponseChapterCommentResponse.isLastPage: Boolean get() = page >= totalPages - 1

/** A new root can push a visible root beyond the refreshed page. Keep it until that page is fetched again. */
private fun List<ChapterCommentResponse>.keepingVisibleTail(previous: List<ChapterCommentResponse>,
    endReached: Boolean): List<ChapterCommentResponse> {
    val boundary = lastOrNull()

    if (endReached || boundary == null) return this

    val known = mapTo(mutableSetOf()) { it.id }
    val earlier = previous.filter {
        val byDate = it.createdAt.compareTo(boundary.createdAt)
        it.id !in known && (byDate < 0 || (byDate == 0 && it.id < boundary.id))
    }

    return this + earlier
}
