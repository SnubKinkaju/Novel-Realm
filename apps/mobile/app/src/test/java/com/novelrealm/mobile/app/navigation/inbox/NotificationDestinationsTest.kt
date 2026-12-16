package com.novelrealm.mobile.app.navigation.inbox

import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.core.data.catalog.chapterRefResponse
import com.novelrealm.mobile.core.data.catalog.novelRefResponse
import com.novelrealm.mobile.core.data.communitybook.CommunityChapter
import com.novelrealm.mobile.core.data.communitybook.CommunityNovel
import com.novelrealm.mobile.core.data.communitybook.CommunityRefs
import com.novelrealm.mobile.feature.inbox.overview.InboxRoute
import com.novelrealm.mobile.feature.messages.conversation.ConversationRoute
import com.novelrealm.mobile.feature.novel.overview.NovelRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import org.junit.Assert.assertEquals
import org.junit.Test

private val novel = CommunityNovel(1)

class NotificationDestinationsTest {
    @Test
    fun aPushOfACommentLeadsToItsPassageOrToTheDiscussionUnderTheChapter() {
        val passage = PushTarget(30, novelId = 1, chapterId = 10, block = 4, commentId = 8)
        val chapter = PushTarget(30, novelId = 1, chapterId = 10, openComments = true, commentId = 8)

        assertEquals(CommunityChapter(novel, 10, block = 4, commentId = 8), routeOf(passage))
        assertEquals(CommunityChapter(novel, 10, commentId = 8, openComments = true), routeOf(chapter))
    }

    @Test
    fun aPushCarriesTheLocatorsItsDataNamed() {
        val novelRef = novelRefResponse(1)
        val chapterRef = chapterRefResponse(10, 3)
        val target = PushTarget(30, novelId = 1, chapterId = 10, block = 4, novelRef = CommunityRefs.encode(novelRef),
            chapterRef = CommunityRefs.encode(chapterRef))

        assertEquals(CommunityChapter(CommunityNovel(1, novelRef), 10, chapterRef, block = 4), routeOf(target))
    }

    @Test
    fun aPushWithoutItsChapterOrNovelFallsBackToTheNovelOrTheInbox() {
        assertEquals(novel, routeOf(PushTarget(30, novelId = 1)))
        assertEquals(InboxRoute, routeOf(PushTarget(30)))
    }

    @Test
    fun aPushOfThePhoneItselfOrOfAConversationOpensItsRouteAtOnce() {
        assertEquals(ReaderRoute(10), routeOf(PushTarget(0, novelId = 1, chapterId = 10, local = true)))
        assertEquals(NovelRoute(1, fromSource = false), routeOf(PushTarget(0, novelId = 1, local = true)))
        assertEquals(ConversationRoute(conversationId = 5), routeOf(PushTarget(30, conversationId = 5)))
    }
}
