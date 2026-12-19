package com.novelrealm.mobile.feature.messages.compose

import com.novelrealm.client.model.ConversationStatus
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.MessagingCandidateResponse
import com.novelrealm.client.model.MessagingReach
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewMessageViewModelTest {
    private val margaux = DirectMemberResponse(avatarUrl = null, id = 2, pseudo = "Margaux")
    private val kenji = DirectMemberResponse(avatarUrl = null, id = 3, pseudo = "Kenji")
    private val recent = DirectConversationResponse(false, 9, null, margaux, false, false,
        ConversationStatus.ACTIVE, 0)

    private fun candidate(member: DirectMemberResponse, reach: MessagingReach) =
        MessagingCandidateResponse(null, null, null, true, false, member, reach)

    @Test
    fun recentsComeFirstAndNobodyShowsTwice() {
        val state = NewMessageUiState(recents = listOf(recent), candidates = listOf(
            candidate(margaux, MessagingReach.OPEN), candidate(kenji, MessagingReach.REQUEST)))

        assertEquals(listOf("header-recent", "person-2", "header-following", "person-3"),
            state.rows().map { it.key })
        assertEquals(9L, (state.rows()[1] as NewMessageRow.Person).conversationId)
    }

    @Test
    fun aFormerMemberNeverAppearsAsARecipientEvenWithStaleDetails() {
        val former = recent.copy(member = margaux.copy(deleted = true))
        val state = NewMessageUiState(recents = listOf(former),
            recentDetails = mapOf(margaux.id to candidate(margaux, MessagingReach.OPEN)))

        assertTrue(state.rows().isEmpty())
    }

    @Test
    fun aSearchShowsOnlyItsResults() {
        val state = NewMessageUiState(query = "ken", recents = listOf(recent),
            candidates = listOf(candidate(kenji, MessagingReach.OPEN)))

        assertEquals(listOf("person-3"), state.rows().map { it.key })
    }

    @Test
    fun theLineSaysWhereTheMessageGoesBeforeTheRelation() {
        val open = NewMessageRow.Person(2, "Margaux", null, 0, reach = MessagingReach.OPEN)
        val request = open.copy(reach = MessagingReach.REQUEST, following = true)
        val closed = open.copy(reach = MessagingReach.CLOSED, followsYou = true)

        assertNull(open.line)
        assertEquals(UiText.Resource(R.string.messages_compose_request_delivery_state), request.line)
        assertTrue(request.toRequests)
        assertEquals(UiText.Resource(R.string.messages_compose_cannot_receive_state), closed.line)
        assertFalse(closed.enabled)
    }

    @Test
    fun theLineNamesTheRelationThenFallsBackOnTheBio() {
        val person = NewMessageRow.Person(2, "Margaux", null, 0, bio = " Team Sunny ", reach = MessagingReach.OPEN)

        assertEquals(UiText.Resource(R.string.messages_compose_mutual_follow_state),
            person.copy(following = true, followsYou = true).line)
        assertEquals(UiText.Resource(R.string.messages_compose_follows_you_state), person.copy(followsYou = true).line)
        assertEquals(UiText.Resource(R.string.messages_compose_following_state), person.copy(following = true).line)
        assertEquals(UiText.Raw("Team Sunny"), person.line)
    }

    @Test
    fun aRecentReadsLikeAFollowedPersonOnceItsDetailsArrive() {
        val details = MessagingCandidateResponse("Team Sunny", null, 9, true, true, margaux, MessagingReach.CLOSED)
        val state = NewMessageUiState(recents = listOf(recent), recentDetails = mapOf(margaux.id to details))
        val row = state.rows()[1] as NewMessageRow.Person

        assertEquals("Team Sunny", row.bio)
        assertEquals(9L, row.conversationId)
        assertFalse(row.enabled)
    }
}
