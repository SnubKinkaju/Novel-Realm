package com.novelrealm.mobile.feature.inbox.alerts

import com.novelrealm.client.model.SocialNoticeResponse
import com.novelrealm.mobile.feature.inbox.feed.inboxNotice
import org.junit.Assert.assertEquals
import org.junit.Test

class NoticeHeadlineTest {
    @Test
    fun aReplyAndAMentionNameTheirActorInBold() {
        assertEquals(listOf(HeadlinePart("Bob", strong = true), HeadlinePart(" a répondu à votre commentaire")),
            single(inboxNotice("bell-1")).headline())
        assertEquals("Quelqu’un vous mentionne",
            text(single(inboxNotice("bell-2", KIND_MENTION).copy(actorPseudo = " "))))
    }

    @Test
    fun aGroupNamesTwoPeopleOrTheLatestAndHowManyOthers() {
        val lea = inboxNotice("bell-3", KIND_REACTION).copy(actorId = 1, actorPseudo = "Léa")
        val marc = lea.copy(id = "bell-2", actorId = 2, actorPseudo = "Marc")

        assertEquals("Léa a réagi à votre commentaire", text(single(lea)))
        assertEquals("Léa et Marc ont réagi à votre commentaire", text(NoticeGroup(listOf(lea, marc))))
        assertEquals("Léa et 1 autre ont réagi à votre commentaire", text(single(lea.copy(eventCount = 2))))
        assertEquals("Léa et 2 autres ont réagi à votre commentaire",
            text(NoticeGroup(listOf(lea.copy(eventCount = 3), marc.copy(eventCount = 2)))))
    }

    @Test
    fun theFollowEventsSayWhatHappenedToTheRelationship() {
        val follower = inboxNotice("social-1", KIND_FOLLOWER)

        assertEquals("Bob vous suit", text(single(follower)))
        assertEquals("Bob et Ann vous suivent",
            text(NoticeGroup(listOf(follower, follower.copy(id = "social-0", actorId = 15, actorPseudo = "Ann")))))
        assertEquals("Bob souhaite vous suivre", text(single(inboxNotice("social-2", KIND_REQUEST))))
        assertEquals("Bob a accepté votre demande d’abonnement", text(single(inboxNotice("social-3", KIND_ACCEPTED))))
    }

    @Test
    fun aChapterNamesItsNovelAndAFutureKindStaysNeutral() {
        val chapter = inboxNotice("bell-4", KIND_CHAPTER).copy(novelTitle = "Les Marées", chapterNumber = 12)

        assertEquals(listOf(HeadlinePart("Les Marées", strong = true)), single(chapter).headline())
        assertEquals(NoticePreview.Text("Chapitre 12"), chapter.preview())
        assertEquals(NoticePreview.Text("3 nouveaux chapitres"), chapter.copy(eventCount = 3).preview())
        assertEquals("Nouvelle notification", text(single(inboxNotice("social-9", "FUTURE"))))
    }

    @Test
    fun aWithheldTextShowsTheSpoilerLineOnlyWhereAPlaceExists() {
        val reply = inboxNotice("bell-5")

        assertEquals(NoticePreview.Text("Un passage"), reply.preview())
        assertEquals(NoticePreview.Masked, reply.copy(excerpt = null).preview())
        assertEquals(NoticePreview.None, reply.copy(excerpt = null, chapterId = null).preview())
        assertEquals(NoticePreview.None, inboxNotice("social-4", KIND_FOLLOWER).preview())
    }

    @Test
    fun theMetaLinePlacesACommentInItsChapterBeforeItsTime() {
        assertEquals("Dune · Ch. 5 · il y a 2 h", inboxNotice("bell-6").metaLine("il y a 2 h"))
        assertEquals("il y a 2 h", inboxNotice("social-5", KIND_FOLLOWER).metaLine("il y a 2 h"))
    }

    private fun single(notice: SocialNoticeResponse) = NoticeGroup(listOf(notice))

    private fun text(group: NoticeGroup) = group.headline().joinToString("") { it.text }
}
