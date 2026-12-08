package com.novelrealm.mobile.app.navigation.inbox

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.core.data.account.MemberListTab
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.navigation.screen
import com.novelrealm.mobile.feature.inbox.overview.InboxNavigation
import com.novelrealm.mobile.feature.inbox.overview.InboxRoute
import com.novelrealm.mobile.feature.inbox.overview.InboxScreen
import com.novelrealm.mobile.feature.member.lists.MemberListsRoute
import com.novelrealm.mobile.feature.messages.conversation.ConversationRoute
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute
import com.novelrealm.mobile.feature.profile.visit.PublicProfileRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute

internal fun EntryProviderScope<NavKey>.inboxDestinations(stack: RouteStack) {
    screen<InboxRoute>(stack) { nav ->
        InboxScreen(InboxNavigation(
            onBack = nav.back,
            onOpenChapter = { place ->
                nav.navigate(readerRouteOf(place.novelId, place.chapterId, place.blockIndex, place.commentId))
            },
            onOpenMember = { nav.navigate(PublicProfileRoute(it)) },
            onOpenFollowers = { viewer, fresh ->
                nav.navigate(MemberListsRoute(viewer, tab = MemberListTab.Followers, owner = true, fresh = fresh))
            },
            onOpenNovel = { nav.navigate(NovelDetailRoute(it)) },
        ))
    }
}

/**
 * The reader at a comment, highlighted, as the comments of a profile open it: in the « Commentaires » of [block], or
 * in the discussion under the chapter when [block] is null. Without a comment, the chapter opens as from its novel.
 */
internal fun readerRouteOf(novelId: Long, chapterId: Long, block: Int?, commentId: Long?): ReaderRoute = when {
    commentId == null -> ReaderRoute(novelId, chapterId)
    block == null -> ReaderRoute(novelId, chapterId, openComments = true, commentId = commentId)
    else -> ReaderRoute(novelId, chapterId, block = block, commentId = commentId)
}

/** Where a tapped push leads: the same places as the rows of the inbox. */
internal fun routeOf(target: PushTarget): Any {
    target.conversationId?.let { return ConversationRoute(conversationId = it) }

    val novelId = target.novelId
    val chapterId = target.chapterId
    val block = target.block

    return when {
        novelId == null -> InboxRoute
        chapterId == null -> NovelDetailRoute(novelId)
        target.commentId != null -> readerRouteOf(novelId, chapterId, block, target.commentId)
        block != null -> ReaderRoute(novelId, chapterId, block = block)
        else -> ReaderRoute(novelId, chapterId, openComments = target.openComments)
    }
}
