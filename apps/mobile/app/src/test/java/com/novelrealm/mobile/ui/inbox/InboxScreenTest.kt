package com.novelrealm.mobile.ui.inbox

import com.novelrealm.mobile.data.remote.dto.discussion.MyCommentDto
import com.novelrealm.mobile.data.remote.dto.discussion.NotificationDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val NOVEL_ID = 7L
private const val CHAPTER_ID = 70L
private const val BLOCK = 12

class InboxScreenTest {

    @Test
    fun aReplyOnAPassageOpensThePassage() {
        val notification = NotificationDto(
            id = 1,
            novelId = NOVEL_ID,
            chapterId = CHAPTER_ID,
            commentKind = "PASSAGE_COMMENT",
            blockIndex = BLOCK,
        )

        assertEquals(ChapterTarget(NOVEL_ID, CHAPTER_ID, BLOCK, openComments = false), notificationTarget(notification))
    }

    @Test
    fun aReplyAtTheEndOfAChapterOpensItsDiscussion() {
        val notification = NotificationDto(
            id = 1,
            novelId = NOVEL_ID,
            chapterId = CHAPTER_ID,
            commentKind = "CHAPTER_COMMENT",
        )

        assertEquals(ChapterTarget(NOVEL_ID, CHAPTER_ID, -1, openComments = true), notificationTarget(notification))
    }

    @Test
    fun aPassageThatLeftTheChapterOpensTheChapterAtTheTop() {
        val comment = MyCommentDto(kind = "PASSAGE", id = 1, novelId = NOVEL_ID, chapterId = CHAPTER_ID)

        assertEquals(ChapterTarget(NOVEL_ID, CHAPTER_ID, -1, openComments = false), commentTarget(comment))
    }

    @Test
    fun aDeletedNovelOrChapterLeadsNowhere() {
        assertNull(notificationTarget(NotificationDto(id = 1, novelId = NOVEL_ID)))
        assertNull(commentTarget(MyCommentDto(kind = "CHAPTER", id = 1, chapterId = CHAPTER_ID)))
    }
}
