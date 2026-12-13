package com.novelrealm.mobile.app.notify.display

import com.novelrealm.client.model.NotificationType
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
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
        assertEquals(PushText(UiText.Resource(R.string.notification_reply_title, listOf(UiText.Raw("Bob"))),
            UiText.Resource(R.string.notification_place_message, listOf(UiText.Raw("Roman"),
                UiText.Resource(R.string.notification_chapter_number_short, listOf(UiText.Raw("3")))))),
            pushTextOf(REPLY))
    }

    @Test
    fun aMentionWithoutActorNorPlaceStillReads() {
        val mention = REPLY.copy(
            type = NotificationType.MENTION,
            actorPseudo = null,
            novelTitle = null,
            chapterNumber = null,
        )

        assertEquals(PushText(UiText.Resource(R.string.notification_mention_title,
            listOf(UiText.Resource(R.string.notification_someone_label))), null), pushTextOf(mention))
    }

    @Test
    fun groupedReactionsNameTheLatestReactorAndCountTheOthers() {
        val reaction = REPLY.copy(type = NotificationType.REACTION)

        assertEquals(UiText.Resource(R.string.notification_reaction_one_title, listOf(UiText.Raw("Bob"))),
            pushTextOf(reaction).title)
        assertEquals(UiText.Plural(R.plurals.notification_reaction_others_title, 1,
            listOf(UiText.Raw("Bob"), 1)), pushTextOf(reaction.copy(eventCount = 2)).title)
        assertEquals(UiText.Plural(R.plurals.notification_reaction_others_title, 4,
            listOf(UiText.Raw("Bob"), 4)),
            pushTextOf(reaction.copy(eventCount = 5)).title)
    }

    @Test
    fun newChaptersCountTheChaptersOfTheRun() {
        val chapters = REPLY.copy(type = NotificationType.NEW_CHAPTER, actorPseudo = null, chapterNumber = 12)

        assertEquals(PushText(UiText.Raw("Roman"), UiText.Resource(R.string.notification_chapter_released_message,
            listOf(UiText.Raw("12")))), pushTextOf(chapters))
        assertEquals(UiText.Plural(R.plurals.notification_chapters_from_message, 3, listOf(3, UiText.Raw("12"))),
            pushTextOf(chapters.copy(eventCount = 3)).body)
    }

    @Test
    fun aKindThisVersionDoesNotKnowGuessesNothing() {
        val unknown = REPLY.copy(type = NotificationType.UNKNOWN_DEFAULT_OPEN_API)

        assertEquals(PushText(UiText.Resource(R.string.notification_unknown_title),
            UiText.Resource(R.string.notification_place_message, listOf(UiText.Raw("Roman"),
                UiText.Resource(R.string.notification_chapter_number_short, listOf(UiText.Raw("3")))))),
            pushTextOf(unknown))
    }
}
