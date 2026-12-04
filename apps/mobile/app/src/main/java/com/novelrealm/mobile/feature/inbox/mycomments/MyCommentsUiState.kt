package com.novelrealm.mobile.feature.inbox.mycomments

import com.novelrealm.client.model.Kind
import com.novelrealm.client.model.MyCommentResponse
import com.novelrealm.client.model.PageResponseMyCommentResponse

/** [actionError] is the failure of a deletion, shown over the list without replacing it. */
data class MyCommentsUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val comments: List<MyCommentResponse> = emptyList(),
    val total: Long = 0,
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val actionError: String? = null,
)

/** A comment and a passage comment may share an id: they live in two tables of the server. */
internal val MyCommentResponse.feedKey: String get() = "$kind-$id"

/** A passage comment opens the thread of its passage and is deleted by the passage route. */
internal val MyCommentResponse.isPassage: Boolean get() = kind == Kind.PASSAGE

internal val MyCommentsUiState.canLoadMore: Boolean get() = !isLoading && !isLoadingMore && !endReached

internal fun MyCommentsUiState.firstPageLoaded(page: PageResponseMyCommentResponse): MyCommentsUiState =
    copy(isLoading = false, comments = page.content, total = page.totalElements, endReached = page.isLastPage)

internal fun MyCommentsUiState.nextPageLoaded(page: PageResponseMyCommentResponse): MyCommentsUiState =
    copy(
        isLoadingMore = false,
        comments = (comments + page.content).distinctBy { it.feedKey },
        endReached = page.isLastPage,
    )

internal fun MyCommentsUiState.without(comment: MyCommentResponse): MyCommentsUiState =
    copy(
        comments = comments.filterNot { it.feedKey == comment.feedKey },
        total = (total - 1).coerceAtLeast(0),
        actionError = null,
    )

private val PageResponseMyCommentResponse.isLastPage: Boolean get() = page >= totalPages - 1
