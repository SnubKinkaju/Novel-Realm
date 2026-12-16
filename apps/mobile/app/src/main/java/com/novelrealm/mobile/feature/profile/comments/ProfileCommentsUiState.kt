package com.novelrealm.mobile.feature.profile.comments

import com.novelrealm.client.model.MemberCommentKind
import com.novelrealm.client.model.MemberCommentResponse
import com.novelrealm.mobile.core.data.communitybook.CommunityNovel
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.ui.noticequeue.PendingCommit
import com.novelrealm.mobile.core.ui.noticequeue.keys
import com.novelrealm.mobile.feature.profile.paging.ProfilePage

/** One comment of the list; [context] is false when the comment above is in the same chapter, which it then omits. */
data class CommentRow(val comment: MemberCommentResponse, val context: Boolean, val first: Boolean = false)

data class ProfileCommentsUiState(
    val owner: Boolean = false,
    val onlyYou: Boolean = false,
    val page: ProfilePage<MemberCommentResponse> = ProfilePage(),
    val removals: List<PendingCommit<MemberCommentResponse>> = emptyList(),
    val message: UiText? = null,
) {
    val rows: List<CommentRow> get() {
        val removed = removals.keys()

        return commentRows(page.items.filterNot { it in removed })
    }
}

sealed interface ProfileCommentsAction {
    data class Load(val first: Boolean) : ProfileCommentsAction
    data class Reveal(val comment: MemberCommentResponse) : ProfileCommentsAction
    data class Delete(val comment: MemberCommentResponse) : ProfileCommentsAction
    data class Resolve(val noticeId: String, val undo: Boolean) : ProfileCommentsAction
    data object MessageShown : ProfileCommentsAction
    data class Open(val comment: MemberCommentResponse) : ProfileCommentsAction
    data class OpenNovel(val novel: CommunityNovel) : ProfileCommentsAction
    data class OpenMember(val memberId: Long) : ProfileCommentsAction
    data object Customize : ProfileCommentsAction
}

/** The chapter of a comment is said once for a run of comments in the same chapter. */
internal fun commentRows(comments: List<MemberCommentResponse>): List<CommentRow> =
    comments.mapIndexed { index, comment ->
        CommentRow(comment, index == 0 || comments[index - 1].chapterId != comment.chapterId, first = index == 0)
    }

/** Comments under chapters and on passages are numbered apart: this tells them apart in one list. */
internal val MemberCommentResponse.rowId: Long get() = id * 2 + if (kind == MemberCommentKind.PASSAGE) 1 else 0

internal val MemberCommentResponse.rowKey: String get() = "${kind.value}/$id"
