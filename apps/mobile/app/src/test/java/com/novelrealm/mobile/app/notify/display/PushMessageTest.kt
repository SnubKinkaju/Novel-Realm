package com.novelrealm.mobile.app.notify.display

import com.novelrealm.client.model.NotificationType
import com.novelrealm.client.model.SourceKind
import com.novelrealm.mobile.core.data.notification.notification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val REPLY_DATA = mapOf(
    "recipientId" to "7",
    "notificationId" to "30",
    "seq" to "51",
    "type" to "COMMENT_REPLY",
    "actorPseudo" to "Bob",
    "novelId" to "1",
    "novelTitle" to "Roman",
    "chapterId" to "10",
    "chapterNumber" to "3",
    "commentKind" to "CHAPTER_COMMENT",
    "commentId" to "8",
)

class PushMessageTest {

    @Test
    fun theDataOfAPushReadsAsTheMessageItShows() {
        val expected = PushMessage(
            seq = 51,
            type = NotificationType.COMMENT_REPLY,
            actorPseudo = "Bob",
            novelTitle = "Roman",
            chapterNumber = 3,
            eventCount = 1,
            target = PushTarget(notificationId = 30, novelId = 1, chapterId = 10, openComments = true, commentId = 8),
        )

        assertEquals(expected, pushMessageOf(REPLY_DATA))
    }

    @Test
    fun aPushWithoutItsIdOrSeqIsNoMessage() {
        assertNull(pushMessageOf(REPLY_DATA - "notificationId"))
        assertNull(pushMessageOf(REPLY_DATA + ("seq" to "soon")))
    }

    @Test
    fun aTypeThisVersionDoesNotKnowStillReads() {
        val message = pushMessageOf(REPLY_DATA + ("type" to "BADGE_EARNED"))

        assertEquals(NotificationType.UNKNOWN_DEFAULT_OPEN_API, message?.type)
    }

    @Test
    fun theCountOfGroupedReactionsIsRead() {
        val message = pushMessageOf(REPLY_DATA + mapOf("type" to "REACTION", "eventCount" to "4"))

        assertEquals(4, message?.eventCount)
    }

    @Test
    fun aNotificationOfTheServerReadsAsItsPush() {
        val passage = notification(id = 30).copy(
            seq = 51,
            type = NotificationType.REACTION,
            novelId = 1,
            chapterId = 10,
            commentKind = SourceKind.PASSAGE_COMMENT,
            blockIndex = 4,
            commentId = 8,
            eventCount = 2,
        )

        val message = pushMessageOf(passage)

        val expected = PushTarget(notificationId = 30, novelId = 1, chapterId = 10, block = 4, commentId = 8)

        assertEquals(expected, message.target)
        assertEquals(2, message.eventCount)
        assertEquals(51L, message.seq)
    }
}
