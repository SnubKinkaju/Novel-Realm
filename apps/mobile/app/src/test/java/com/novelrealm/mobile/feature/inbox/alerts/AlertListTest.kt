package com.novelrealm.mobile.feature.inbox.alerts

import com.novelrealm.client.model.NotificationType
import org.junit.Assert.assertEquals
import org.junit.Test

class AlertListTest {

    @Test
    fun aReplyAndAMentionNameWhoActed() {
        assertEquals(
            AlertHeadline("Bob", " a répondu à ton message"),
            alertHeadline(NotificationType.COMMENT_REPLY, "Bob", 1),
        )

        assertEquals(AlertHeadline("Quelqu'un", " te mentionne"), alertHeadline(NotificationType.MENTION, " ", 1))
    }

    @Test
    fun groupedReactionsCountTheOthers() {
        assertEquals(" a réagi à ton message", alertHeadline(NotificationType.REACTION, "Bob", 1).text)
        assertEquals(" et 1 autre ont réagi à ton message", alertHeadline(NotificationType.REACTION, "Bob", 2).text)
        assertEquals(" et 3 autres ont réagi à ton message", alertHeadline(NotificationType.REACTION, "Bob", 4).text)
    }

    @Test
    fun newChaptersCountTheChaptersWithNoOneActing() {
        assertEquals(AlertHeadline(null, "Nouveau chapitre"), alertHeadline(NotificationType.NEW_CHAPTER, null, 1))
        assertEquals(AlertHeadline(null, "5 nouveaux chapitres"), alertHeadline(NotificationType.NEW_CHAPTER, null, 5))
    }

    // A kind a newer server adds says only that there is something new, rather than guess what it is.
    @Test
    fun aKindThisVersionDoesNotKnowStaysNeutral() {
        val unknown = NotificationType.UNKNOWN_DEFAULT_OPEN_API

        assertEquals(AlertHeadline("Bob", " a du nouveau pour toi"), alertHeadline(unknown, "Bob", 1))
        assertEquals(AlertHeadline(null, "Du nouveau pour toi"), alertHeadline(unknown, null, 1))
    }
}
