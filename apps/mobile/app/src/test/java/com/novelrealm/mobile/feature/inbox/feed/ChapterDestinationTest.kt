package com.novelrealm.mobile.feature.inbox.feed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterDestinationTest {
    @Test
    fun anAnnouncementOpensItsChapterAtTheReadingPosition() {
        assertEquals(ChapterDestination(7, 70), notificationDestination(inboxNotice("bell-3", "NEW_CHAPTER")))
    }

    @Test
    fun chapterAndPassageCommentsKeepTheirExactMessageAndPlace() {
        val row = inboxNotice("bell-1")
        val passage = row.copy(commentKind = "PASSAGE_COMMENT", blockIndex = 2)

        assertEquals(ChapterDestination(7, 70, commentId = 12), notificationDestination(row))
        assertEquals(ChapterDestination(7, 70, blockIndex = 2, commentId = 12), notificationDestination(passage))
    }

    @Test
    fun aWithheldExcerptStillOpensThePlaceTheUserChoseToSee() {
        val masked = inboxNotice("bell-1", "MENTION").copy(excerpt = null, commentKind = "PASSAGE_COMMENT",
            blockIndex = 4)

        assertEquals(ChapterDestination(7, 70, blockIndex = 4, commentId = 12), notificationDestination(masked))
    }

    @Test
    fun aLostPassageAndADeletedChapterNeverOpenAnUnrelatedComment() {
        val row = inboxNotice("bell-1")

        assertNull(notificationDestination(row.copy(commentKind = "PASSAGE_COMMENT", blockIndex = null)))
        assertNull(notificationDestination(row.copy(chapterId = null)))
        assertNull(notificationDestination(row.copy(commentId = null)))
        assertNull(notificationDestination(inboxNotice("social-8", "FUTURE")))
    }
}
