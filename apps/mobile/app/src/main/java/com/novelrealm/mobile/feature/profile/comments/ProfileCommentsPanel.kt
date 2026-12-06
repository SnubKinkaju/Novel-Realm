package com.novelrealm.mobile.feature.profile.comments

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.MemberCommentKind
import com.novelrealm.client.model.MemberCommentResponse
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.ui.noticequeue.RemovalNotice
import com.novelrealm.mobile.core.ui.noticequeue.removalNotices
import com.novelrealm.mobile.feature.profile.content.ProfileContentNavigation
import com.novelrealm.mobile.feature.profile.content.ProfileTabKey
import com.novelrealm.mobile.feature.profile.content.TabSignals
import com.novelrealm.mobile.feature.profile.pager.ProfileTabArgs
import com.novelrealm.mobile.feature.profile.visit.PublicProfileRoute

/** The "Commentaires" tab of a profile. */
@Composable
fun ProfileCommentsPanel(args: ProfileTabArgs, modifier: Modifier = Modifier,
    viewModel: ProfileCommentsViewModel = viewModel(key = ProfileTabKey.viewModelKey("comments", args.member),
        factory = ProfileCommentsViewModel.factory(ProfileTabKey.of(args.member)))) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val navigation = args.navigation
    val onAction: (ProfileCommentsAction) -> Unit = { action ->
        when (action) {
            is ProfileCommentsAction.Open -> navigation.open(destination(action.comment))
            is ProfileCommentsAction.OpenNovel -> navigation.onNovel(action.novelId)
            is ProfileCommentsAction.OpenMember -> navigation.open(PublicProfileRoute(action.memberId))
            ProfileCommentsAction.Customize -> navigation.onCustomize()
            else -> viewModel.onAction(action)
        }
    }

    TabSignals(args, { list.animateScrollToItem(0) }, { viewModel.onAction(ProfileCommentsAction.Load(true)) },
        state.page.refreshing)

    Box(modifier.fillMaxSize()) {
        ProfileCommentsTab(state.copy(onlyYou = args.onlyYou), onAction, args.contentPadding, list)
        NrSnackbarHost(removalNotices(state.removals.map { RemovalNotice(it.rowKey, "Commentaire supprimé") },
            state.message, { viewModel.onAction(ProfileCommentsAction.MessageShown) }) { key, undo ->
            viewModel.onAction(ProfileCommentsAction.Resolve(key, undo))
        }, Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .padding(bottom = args.contentPadding.calculateBottomPadding()))
    }
}

/**
 * The comment in its chapter, where it was written. A comment past the viewer's progress opens too: the viewer chose to
 * open that chapter, and the list hides its text until revealed.
 */
private fun destination(comment: MemberCommentResponse): ProfileContentNavigation {
    val chapter = ProfileContentNavigation.Chapter(comment.novelId, comment.chapterId)
    val block = comment.blockIndex.takeIf { comment.kind == MemberCommentKind.PASSAGE }

    if (comment.kind == MemberCommentKind.PASSAGE && block == null) return chapter

    return ProfileContentNavigation.Comment(chapter, block, comment.id)
}
