package com.novelrealm.mobile.app.navigation.inbox

import com.novelrealm.mobile.app.notify.display.PushTarget
import com.novelrealm.mobile.feature.inbox.overview.InboxRoute
import com.novelrealm.mobile.feature.novel.detail.NovelDetailRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import com.novelrealm.mobile.feature.reader.passage.text.NO_BLOCK
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationDestinationsTest {
    @Test
    fun aPassageCommentOpensItsCommentairesAndAChapterCommentTheDiscussionUnderTheChapter() {
        assertEquals(ReaderRoute(1, 10, block = 4, commentId = 8), readerRouteOf(1, 10, 4, 8))
        assertEquals(ReaderRoute(1, 10, block = NO_BLOCK, openComments = true, commentId = 8),
            readerRouteOf(1, 10, null, 8))
    }

    @Test
    fun aNewChapterOpensTheReaderAsTheNovelWould() {
        assertEquals(ReaderRoute(1, 10), readerRouteOf(1, 10, null, null))
    }

    @Test
    fun aPushOfACommentLeadsWhereItsRowInTheInboxLeads() {
        val passage = PushTarget(30, novelId = 1, chapterId = 10, block = 4, commentId = 8)
        val chapter = PushTarget(30, novelId = 1, chapterId = 10, openComments = true, commentId = 8)

        assertEquals(readerRouteOf(1, 10, 4, 8), routeOf(passage))
        assertEquals(readerRouteOf(1, 10, null, 8), routeOf(chapter))
    }

    @Test
    fun aPushWithoutItsChapterOrNovelFallsBackToTheNovelOrTheInbox() {
        assertEquals(NovelDetailRoute(1), routeOf(PushTarget(30, novelId = 1)))
        assertEquals(InboxRoute, routeOf(PushTarget(30)))
        assertEquals(ReaderRoute(1, 10, block = 4), routeOf(PushTarget(30, novelId = 1, chapterId = 10, block = 4)))
    }
}
