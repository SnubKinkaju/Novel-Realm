package com.novelrealm.mobile.feature.inbox.feed

import com.novelrealm.client.model.Kind
import com.novelrealm.client.model.SourceKind
import com.novelrealm.mobile.core.data.activity.myComment
import com.novelrealm.mobile.core.data.notification.notification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val NOVEL_ID = 7L
private const val CHAPTER_ID = 70L
private const val BLOCK = 12

class ChapterDestinationTest {

    @Test
    fun aReplyOnAPassageOpensThePassage() {
        val notification = notification(id = 1).copy(
            novelId = NOVEL_ID,
            chapterId = CHAPTER_ID,
            commentKind = SourceKind.PASSAGE_COMMENT,
            blockIndex = BLOCK,
        )

        val destination = ChapterDestination(NOVEL_ID, CHAPTER_ID, BLOCK, openComments = false)
        assertEquals(destination, notificationDestination(notification))
    }

    @Test
    fun aReplyAtTheEndOfAChapterOpensItsDiscussion() {
        val notification = notification(id = 1).copy(
            novelId = NOVEL_ID,
            chapterId = CHAPTER_ID,
            commentKind = SourceKind.CHAPTER_COMMENT,
        )

        val destination = ChapterDestination(NOVEL_ID, CHAPTER_ID, -1, openComments = true)
        assertEquals(destination, notificationDestination(notification))
    }

    @Test
    fun aPassageThatLeftTheChapterOpensTheChapterAtTheTop() {
        val comment = myComment(Kind.PASSAGE, id = 1).copy(novelId = NOVEL_ID, chapterId = CHAPTER_ID)

        assertEquals(ChapterDestination(NOVEL_ID, CHAPTER_ID, -1, openComments = false), commentDestination(comment))
    }

    @Test
    fun aNotificationOfADeletedNovelOrChapterLeadsNowhere() {
        assertNull(notificationDestination(notification(id = 1).copy(novelId = NOVEL_ID)))
        assertNull(notificationDestination(notification(id = 1).copy(chapterId = CHAPTER_ID)))
    }
}
