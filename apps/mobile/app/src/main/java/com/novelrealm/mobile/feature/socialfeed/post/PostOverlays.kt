package com.novelrealm.mobile.feature.socialfeed.post

import androidx.compose.runtime.Composable
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.feature.socialfeed.interaction.PostAction
import com.novelrealm.mobile.feature.socialfeed.interaction.PostModeration
import com.novelrealm.mobile.feature.socialfeed.interaction.PostUiState
import com.novelrealm.mobile.feature.socialfeed.menu.BlockDialog
import com.novelrealm.mobile.feature.socialfeed.menu.PostMenuEvents
import com.novelrealm.mobile.feature.socialfeed.menu.PostMenuSheet
import com.novelrealm.mobile.feature.socialfeed.menu.ReportSheet

/** What opens over a post's page: the post's sheet, the report's reasons, « Bloquer », or a reply's sheet. */
@Composable
internal fun PostOverlays(post: SocialPostResponse, page: PostUiState, hooks: PostHooks, send: (PostAction) -> Unit) {
    val local = hooks.local
    val close = { local.overlay = null }

    when (val overlay = local.overlay) {
        PostOverlay.Menu -> PostMenuSheet(post, postMenu(post, hooks, send), close)
        PostOverlay.Report -> ReportSheet(close) { reason ->
            close()
            send(PostAction.Moderate(post, PostModeration.Report, reason))
        }
        PostOverlay.Block -> BlockDialog(post, page.busy, { send(PostAction.Moderate(post, PostModeration.Block)) },
            close)
        is PostOverlay.Reply -> ReplyMenu(overlay.reply, close)
        null -> Unit
    }
}

/** The post's sheet on its page: the same as in the Fil, but a deletion leaves the page once its « Annuler » ends. */
private fun postMenu(post: SocialPostResponse, hooks: PostHooks, send: (PostAction) -> Unit): PostMenuEvents {
    val local = hooks.local

    return PostMenuEvents(
        delete = {
            local.deleting = true
            send(PostAction.Withdrawing(post))
        },
        hide = { send(PostAction.Moderate(post, PostModeration.Hide)) },
        mute = { send(PostAction.Moderate(post, PostModeration.Mute)) },
        report = { local.overlay = PostOverlay.Report },
        block = { local.overlay = PostOverlay.Block },
        download = { hooks.sharing.save(post) },
    )
}

/** One notice at a time: the deletion's « Annuler », the silence's « Annuler », else what failed or was saved. */
internal fun postNotices(page: PostUiState, local: PostPageState, send: (PostAction) -> Unit,
    navigation: PostNavigation): NrNoticeQueue? {
    val post = page.post
    val said = local.said ?: page.notice

    return when {
        local.deleting && post != null -> deleteNotice { performed ->
            local.deleting = false
            send(if (performed) PostAction.Withdrawing(null) else PostAction.Moderate(post, PostModeration.Delete))
        }

        page.removed == PostModeration.Mute && post != null -> muteNotice(post, send, navigation)
        said != null -> NrNoticeQueue(listOf(NrNotice("said-$said", said))) { _, _ ->
            local.said = null
            send(PostAction.ClearNotice)
        }
        else -> null
    }
}

private fun deleteNotice(done: (Boolean) -> Unit) =
    NrNoticeQueue(listOf(NrNotice("delete", "Publication supprimée", "Annuler"))) { _, result ->
        done(result == NrNoticeResult.Performed)
    }

private fun muteNotice(post: SocialPostResponse, send: (PostAction) -> Unit, navigation: PostNavigation) =
    NrNoticeQueue(listOf(NrNotice("mute", "Lecteur en sourdine", "Annuler"))) { _, result ->
        if (result == NrNoticeResult.Performed) send(PostAction.Unmute(post.author.id)) else navigation.back()
    }
