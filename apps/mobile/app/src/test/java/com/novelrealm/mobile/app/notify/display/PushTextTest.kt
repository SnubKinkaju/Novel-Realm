package com.novelrealm.mobile.app.notify.display

import com.novelrealm.client.model.NotificationType
import org.junit.Assert.assertEquals
import org.junit.Test

private val REPLY = PushMessage(
    seq = 1,
    type = NotificationType.COMMENT_REPLY,
    actorPseudo = "Bob",
    novelTitle = "Roman",
    chapterNumber = 3,
    eventCount = 1,
    target = PushTarget(notificationId = 1),
)

class PushTextTest {

    @Test
    fun aReplySaysWhoAnsweredAndWhere() {
        assertEquals(PushText("Bob a répondu à votre commentaire", "Roman · Ch. 3"), pushTextOf(REPLY))
    }

    @Test
    fun aMentionWithoutActorNorPlaceStillReads() {
        val mention = REPLY.copy(
            type = NotificationType.MENTION,
            actorPseudo = null,
            novelTitle = null,
            chapterNumber = null,
        )

        assertEquals(PushText("Quelqu’un vous mentionne", null), pushTextOf(mention))
    }

    @Test
    fun groupedReactionsNameTheLatestReactorAndCountTheOthers() {
        val reaction = REPLY.copy(type = NotificationType.REACTION)

        assertEquals("Bob a réagi à votre commentaire", pushTextOf(reaction).title)
        assertEquals("Bob et 1 autre ont réagi à votre commentaire", pushTextOf(reaction.copy(eventCount = 2)).title)
        assertEquals("Bob et 4 autres ont réagi à votre commentaire", pushTextOf(reaction.copy(eventCount = 5)).title)
    }

    @Test
    fun newChaptersCountTheChaptersOfTheRun() {
        val chapters = REPLY.copy(type = NotificationType.NEW_CHAPTER, actorPseudo = null, chapterNumber = 12)

        assertEquals(PushText("Roman", "Le chapitre 12 est sorti"), pushTextOf(chapters))
        assertEquals("3 nouveaux chapitres, dès le chapitre 12", pushTextOf(chapters.copy(eventCount = 3)).body)
    }

    @Test
    fun aKindThisVersionDoesNotKnowGuessesNothing() {
        val unknown = REPLY.copy(type = NotificationType.UNKNOWN_DEFAULT_OPEN_API)

        assertEquals(PushText("Nouvelle notification", "Roman · Ch. 3"), pushTextOf(unknown))
    }
}
