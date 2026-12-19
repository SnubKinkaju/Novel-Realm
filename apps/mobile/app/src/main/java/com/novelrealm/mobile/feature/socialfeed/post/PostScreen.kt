package com.novelrealm.mobile.feature.socialfeed.post

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.client.model.SocialReplyResponse
import com.novelrealm.mobile.core.data.communitybook.CommunityNovel
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.veil.NrVeilReason
import com.novelrealm.mobile.core.ui.activity.ArticleEvents
import com.novelrealm.mobile.core.ui.activity.PostSkeleton
import com.novelrealm.mobile.core.ui.activity.postVeil
import com.novelrealm.mobile.core.ui.navigation.MoveWhenResumed
import com.novelrealm.mobile.feature.socialfeed.interaction.PostAction
import com.novelrealm.mobile.feature.socialfeed.interaction.PostUiState
import com.novelrealm.mobile.feature.socialfeed.interaction.pendingWithdrawal
import com.novelrealm.mobile.feature.socialfeed.interaction.PostViewModel
import com.novelrealm.mobile.feature.socialfeed.menu.PostSharing
import com.novelrealm.mobile.feature.socialfeed.menu.rememberPostSharing

/** What the page of a post has open over it: the post's sheet, the report, the block, a reply's sheet or report. */
internal sealed interface PostOverlay {
    data object Menu : PostOverlay
    data object Report : PostOverlay
    data object Block : PostOverlay
    data class Reply(val reply: SocialReplyResponse) : PostOverlay
    data class ReplyReport(val reply: SocialReplyResponse) : PostOverlay
}

/** The page's own state: what is open over it, the reply bar's focus, a note the page shows once. */
@Stable
internal class PostPageState(opened: Boolean, focus: Boolean) {
    var overlay by mutableStateOf<PostOverlay?>(null)
    var unveiled by mutableStateOf(opened)
    var focusReply by mutableStateOf(focus)
    var said by mutableStateOf<UiText?>(null)

    companion object {
        val Saver: Saver<PostPageState, Any> = listSaver(
            save = { listOf(it.unveiled, it.focusReply) },
            restore = { PostPageState(it[0], it[1]) },
        )
    }
}

@Composable
private fun rememberPostPageState(route: PostRoute): PostPageState =
    rememberSaveable(route.postId, saver = PostPageState.Saver) { PostPageState(false, route.focusReply) }

/**
 * A post on its own, as X shows it: the focused post, one line, its replies newest first, and the reply bar docked
 * above the keyboard. « … » opens the same sheet as a long press in the Fil.
 */
@Composable
fun PostScreen(route: PostRoute, navigation: PostNavigation, modifier: Modifier = Modifier,
    model: PostViewModel = viewModel(factory = PostViewModel.Factory)) {
    val current by model.uiState.collectAsStateWithLifecycle()
    val page = current.pendingWithdrawal()
    val send = model::onAction
    val local = rememberPostPageState(route)
    val sharing = rememberPostSharing(navigation.feed) { local.said = it }
    val veil = page.post?.postVeil(page.revealed || local.unveiled)
    val hooks = PostHooks(navigation, sharing, local, veil)

    ThreadEffects(route, page, hooks, send)

    val bar = NrTopBarSpec(stringResource(com.novelrealm.mobile.R.string.feed_post_title), navigation.back,
        actions = { PostActionsButton(page, local) })
    val feedback = NrScreenFeedback(notices = postNotices(page, local, send))

    NrScreen(NrFrame.Detail(bar, bottomBar = { ReplyBarSlot(page, hooks, send) }), feedback, modifier) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PostFeedback(page, send)

            when {
                page.removed != null -> Unit
                page.post != null -> PostThread(page, hooks, send)
                page.error == null -> PostSkeleton(rows = 1)
            }
        }
    }

    page.post?.let { PostOverlays(it, page, hooks, send) }
}

/** What the page's parts share: the way out, the share sheet and the page's own state. */
internal class PostHooks(val navigation: PostNavigation, val sharing: PostSharing, val local: PostPageState,
    val veil: NrVeilReason?)

@Composable
private fun PostActionsButton(page: PostUiState, local: PostPageState) {
    if (page.post?.deleted != false || page.removed != null || page.deleting.isNotEmpty()) return

    NrIconButton(NrIconButtonSpec(
        stringResource(com.novelrealm.mobile.R.string.feed_post_actions_description), Icons.Outlined.MoreVert,
    ),
        { local.overlay = PostOverlay.Menu })
}

@Composable
private fun ReplyBarSlot(page: PostUiState, hooks: PostHooks, send: (PostAction) -> Unit) {
    val post = page.post ?: return

    if (hooks.veil != null || page.removed != null) return

    PostReplyBar(page, hooks.local) { send(PostAction.Reply(post.id, page.revealed, it)) }
}

@Composable
private fun PostThread(page: PostUiState, hooks: PostHooks, send: (PostAction) -> Unit) {
    val post = page.post ?: return
    val list = rememberLazyListState()
    val events = postEvents(post, page, hooks, send)

    RepliedEffect(page, list)

    LazyColumn(Modifier.fillMaxSize(), list) {
        item(key = "post") { FocusedPost(post, events, hooks.veil) }

        if (hooks.veil == null) {
            items(page.replies, key = { it.id }) { reply ->
                ReplyRow(reply, hooks.navigation.feed.member) { hooks.local.overlay = PostOverlay.Reply(reply) }
            }

            page.nextCursor?.let { cursor ->
                item(key = "more") {
                    NrButton(NrButtonSpec(
                        stringResource(com.novelrealm.mobile.R.string.feed_more_replies_label), NrButtonKind.Text,
                    ),
                        { send(PostAction.Replies(post.id, page.revealed, cursor)) })
                }
            }
        }
    }
}

/** A reply just sent lands first under the post; the list brings it into view. */
@Composable
private fun RepliedEffect(page: PostUiState, list: LazyListState) {
    var seen by rememberSaveable { mutableStateOf(page.sent) }

    LaunchedEffect(page.sent) {
        if (page.sent != null && page.sent != seen) list.animateScrollToItem(1)
        seen = page.sent
    }
}

@Composable
private fun postEvents(post: SocialPostResponse, page: PostUiState, hooks: PostHooks,
    send: (PostAction) -> Unit): ArticleEvents {
    val feed = hooks.navigation.feed
    val haptics = rememberNrHaptics()
    val menu = {
        haptics.longPress()
        hooks.local.overlay = PostOverlay.Menu
    }

    return ArticleEvents(
        author = { feed.member(post.author.id) },
        book = { post.book?.let { feed.novel(CommunityNovel(it.novelId, it.novelRef)) } },
        media = { index -> feed.media(post, index) },
        reveal = {
            if (post.spoilerHidden) send(PostAction.Read(post.id, true)) else hooks.local.unveiled = true
        },
        react = {
            haptics.tick()
            send(PostAction.React(post, page.revealed))
        },
        open = {},
        menu = menu,
        card = { width -> feed.printCard(post, width) },
        reply = { hooks.local.focusReply = true },
        share = { hooks.sharing.share(post) },
        send = { feed.send(post) },
    )
}

@Composable
private fun ThreadEffects(route: PostRoute, page: PostUiState, hooks: PostHooks, send: (PostAction) -> Unit) {
    val post = page.post
    val dispatch by rememberUpdatedState(send)

    SideEffect(route) {
        if (post == null && page.error == null && page.removed == null) {
            dispatch(PostAction.Read(route.postId, route.revealed))
        }
    }

    val open = post?.takeIf { hooks.veil == null && page.removed == null }
    SideEffect(open?.id, page.revealed, page.busy) {
        val waiting = !page.busy && !page.repliesLoaded && page.error == null

        if (open != null && waiting) {
            dispatch(PostAction.Replies(open.id, page.revealed, null))
        }
    }

    MoveWhenResumed(page.removed != null) { hooks.navigation.back() }
}

/** A post that could not load or a write that failed: the reason, and « Réessayer » when it can be. */
@Composable
private fun PostFeedback(page: PostUiState, send: (PostAction) -> Unit) {
    page.error?.let { message ->
        NrText(NrTextRole.Secondary, message.resolve(), Modifier.padding(horizontal = NrSpace.lg))

        val failed = page.failed
        val label = stringResource(
            if (failed == null) com.novelrealm.mobile.R.string.common_close
            else com.novelrealm.mobile.R.string.common_retry,
        )

        NrButton(NrButtonSpec(label, NrButtonKind.Text), { send(failed ?: PostAction.ClearError) })
    }
}
