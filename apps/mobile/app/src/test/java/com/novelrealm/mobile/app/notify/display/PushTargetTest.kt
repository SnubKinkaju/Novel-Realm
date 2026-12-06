package com.novelrealm.mobile.app.notify.display

import com.novelrealm.client.model.NotificationType
import com.novelrealm.client.model.SourceKind
import org.junit.Assert.assertEquals
import org.junit.Test

private val CHAPTER_COMMENT = PushPlace(novelId = 1, chapterId = 10, commentKind = SourceKind.CHAPTER_COMMENT, null)

class PushTargetTest {

    @Test
    fun aChapterCommentLeadsToTheDiscussionOfTheChapter() {
        val target = targetOf(30, NotificationType.MENTION, CHAPTER_COMMENT)

        assertEquals(PushTarget(notificationId = 30, novelId = 1, chapterId = 10, openComments = true), target)
    }

    @Test
    fun aPassageCommentLeadsToItsPassage() {
        val place = CHAPTER_COMMENT.copy(commentKind = SourceKind.PASSAGE_COMMENT, blockIndex = 6)

        val target = targetOf(30, NotificationType.REACTION, place)

        assertEquals(PushTarget(30, novelId = 1, chapterId = 10, block = 6), target)
    }

    @Test
    fun newChaptersLeadToTheAnnouncedChapterOrItsNovel() {
        val place = PushPlace(novelId = 1, chapterId = 10, commentKind = null, blockIndex = null)

        assertEquals(PushTarget(30, novelId = 1, chapterId = 10), targetOf(30, NotificationType.NEW_CHAPTER, place))
        assertEquals(PushTarget(30, novelId = 1),
            targetOf(30, NotificationType.NEW_CHAPTER, place.copy(chapterId = null)))
    }

    @Test
    fun anOldPayloadWithoutACommentKindCannotOpenTheOtherTablesMessage() {
        val place = CHAPTER_COMMENT.copy(commentKind = null, commentId = 8)

        assertEquals(PushTarget(30, novelId = 1, chapterId = 10, openComments = true),
            targetOf(30, NotificationType.COMMENT_REPLY, place))
    }

    @Test
    fun aNotificationWhoseNovelIsGoneLeadsOnlyIntoTheApp() {
        val place = CHAPTER_COMMENT.copy(novelId = null)

        assertEquals(PushTarget(30), targetOf(30, NotificationType.COMMENT_REPLY, place))
    }
}
