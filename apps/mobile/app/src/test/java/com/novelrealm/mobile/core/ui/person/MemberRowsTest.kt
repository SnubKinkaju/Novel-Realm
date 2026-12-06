package com.novelrealm.mobile.core.ui.person

import com.novelrealm.client.model.MemberFaceResponse
import com.novelrealm.client.model.MemberRelationStatus
import com.novelrealm.client.model.MemberSummaryResponse
import com.novelrealm.client.model.NovelFaceResponse
import com.novelrealm.client.model.SuggestionKind
import com.novelrealm.client.model.SuggestionReasonResponse
import com.novelrealm.mobile.core.ui.profilecard.FollowRelation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MemberRowsTest {
    private fun member(relation: MemberRelationStatus, followsYou: Boolean = false, private: Boolean = false) =
        MemberSummaryResponse(avatarUrl = null, bio = null, followsYou = followsYou, id = 4, privateProfile = private,
            pseudo = "Lea", relation = relation)

    private fun reason(kind: SuggestionKind, count: Long) = SuggestionReasonResponse(faceCount = count,
        faces = listOf(MemberFaceResponse(null, 1, "Marc"), MemberFaceResponse(null, 2, "Ilyas")), kind = kind,
        novelCount = count, novels = listOf(NovelFaceResponse(null, 9, "Dune")))

    @Test
    fun aFollowerNotFollowedBackGetsFollowBackAndTheViewersOwnRowNoPill() {
        assertEquals(FollowRelation.FollowBack, member(MemberRelationStatus.NONE, followsYou = true).followRelation())
        assertEquals(FollowRelation.Request, member(MemberRelationStatus.NONE, private = true).followRelation())
        assertEquals(FollowRelation.Pending, member(MemberRelationStatus.REQUESTED).followRelation())
        assertEquals(FollowRelation.Following,
            member(MemberRelationStatus.FOLLOWING, followsYou = true).followRelation())
        assertNull(member(MemberRelationStatus.SELF).followRelation())
    }

    @Test
    fun aCompactRowSaysTheRelationInOneWord() {
        assertEquals("Abonné", relationLabel(MemberRelationStatus.FOLLOWING, followsYou = true))
        assertEquals("En attente", relationLabel(MemberRelationStatus.REQUESTED, followsYou = false))
        assertEquals("Vous suit", relationLabel(MemberRelationStatus.NONE, followsYou = true))
        assertNull(relationLabel(MemberRelationStatus.NONE, followsYou = false))
    }

    @Test
    fun eachReasonReadsAsAFrenchSentence() {
        assertEquals("Lit aussi Dune", reason(SuggestionKind.SHARED_NOVELS, 1).toPersonReason()?.text()?.text)
        assertEquals("3 romans en commun", reason(SuggestionKind.SHARED_NOVELS, 3).toPersonReason()?.text()?.text)
        assertEquals("lit aussi Dune",
            reason(SuggestionKind.SHARED_NOVELS, 1).toPersonReason()?.text(capital = false)?.text)
        assertEquals("Suivi par Marc et Ilyas", reason(SuggestionKind.FOLLOWED_BY, 2).toPersonReason()?.text()?.text)
        assertEquals("Suivi par Marc et 4 autres", reason(SuggestionKind.FOLLOWED_BY, 5).toPersonReason()?.text()?.text)
        assertNull(reason(SuggestionKind.FOLLOWS_YOU, 0).toPersonReason())
    }

    @Test
    fun theSecondLineSaysTheRelationThenTheReasonOrElseTheBio() {
        val follower = member(MemberRelationStatus.NONE, followsYou = true)
        val reason = reason(SuggestionKind.SHARED_NOVELS, 1).toPersonReason()

        assertEquals("Vous suit · lit aussi Dune", follower.toPersonRow(MemberRowLook(reason = reason)).detail()?.text)
        assertEquals("Lit aussi Dune",
            member(MemberRelationStatus.NONE).toPersonRow(MemberRowLook(reason = reason)).detail()?.text)
        assertEquals("Vous suit", member(MemberRelationStatus.NONE, followsYou = true).toCompactRow().detail()?.text)
        assertEquals("Abonné", member(MemberRelationStatus.FOLLOWING).toCompactRow().detail()?.text)
        assertNull(member(MemberRelationStatus.NONE).toCompactRow().detail())
    }
}
