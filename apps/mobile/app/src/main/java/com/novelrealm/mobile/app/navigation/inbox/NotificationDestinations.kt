package com.novelrealm.mobile.app.navigation.inbox

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.novelrealm.mobile.app.navigation.book.openBook
import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.core.data.account.MemberListTab
import com.novelrealm.mobile.core.data.communitybook.CommunityBook
import com.novelrealm.mobile.core.data.communitybook.CommunityChapter
import com.novelrealm.mobile.core.data.communitybook.CommunityNovel
import com.novelrealm.mobile.core.data.communitybook.CommunityRefs
import com.novelrealm.mobile.core.ui.backstack.RouteStack
import com.novelrealm.mobile.core.ui.navigation.screen
import com.novelrealm.mobile.feature.inbox.overview.InboxNavigation
import com.novelrealm.mobile.feature.inbox.overview.InboxRoute
import com.novelrealm.mobile.feature.inbox.overview.InboxScreen
import com.novelrealm.mobile.feature.member.lists.MemberListsRoute
import com.novelrealm.mobile.feature.messages.conversation.ConversationRoute
import com.novelrealm.mobile.feature.novel.overview.NovelRoute
import com.novelrealm.mobile.feature.profile.visit.PublicProfileRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute

/** The inbox, whose rows open their chapter through [books], resolved on the phone's database. */
internal fun EntryProviderScope<NavKey>.inboxDestinations(stack: RouteStack, books: (CommunityBook) -> Unit) {
    screen<InboxRoute>(stack) { nav ->
        InboxScreen(InboxNavigation(
            onBack = nav.back,
            onOpenChapter = { chapter -> nav.openBook(chapter, books) },
            onOpenMember = { nav.navigate(PublicProfileRoute(it)) },
            onOpenFollowers = { viewer, fresh ->
                nav.navigate(MemberListsRoute(viewer, tab = MemberListTab.Followers, owner = true, fresh = fresh))
            },
        ))
    }
}

/**
 * Where a tapped push leads: the same places as the rows of the inbox. A book of the community comes back as the
 * [CommunityBook] its locators name, which the root resolves; one the phone posted itself names its own rows.
 */
internal fun routeOf(target: PushTarget): Any {
    val conversationId = target.conversationId
    val novelId = target.novelId

    return when {
        conversationId != null -> ConversationRoute(conversationId = conversationId)
        novelId == null -> InboxRoute
        target.local -> target.chapterId?.let(::ReaderRoute) ?: NovelRoute(novelId, fromSource = false)
        else -> communityBook(target, novelId)
    }
}

private fun communityBook(target: PushTarget, novelId: Long): CommunityBook {
    val novel = CommunityNovel(novelId, CommunityRefs.novel(target.novelRef))

    return target.chapterId?.let {
        CommunityChapter(novel, it, CommunityRefs.chapter(target.chapterRef), block = target.block,
            commentId = target.commentId, openComments = target.openComments)
    } ?: novel
}
