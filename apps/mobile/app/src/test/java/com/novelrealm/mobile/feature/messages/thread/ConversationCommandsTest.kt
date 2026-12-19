package com.novelrealm.mobile.feature.messages.thread

import com.novelrealm.client.api.MemberSafetyApi
import com.novelrealm.client.api.MemberSuggestionApi
import com.novelrealm.client.model.ConversationStatus
import com.novelrealm.client.model.CursorPageResponseMemberSuggestionResponse
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.MemberSuggestionResponse
import com.novelrealm.mobile.core.data.account.MemberApiFixture
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.account.RelationshipRepository
import com.novelrealm.mobile.core.data.messages.MessageDirectoryRepository
import com.novelrealm.mobile.core.data.messages.MessageRepository
import com.novelrealm.mobile.core.data.readersearch.SuggestionDeck
import com.novelrealm.mobile.core.data.readersearch.SuggestionSource
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.data.session.TokenStore
import com.novelrealm.mobile.feature.messages.conversation.ConversationAction
import com.novelrealm.mobile.feature.messages.conversation.ConversationExit
import com.novelrealm.mobile.feature.messages.conversation.ConversationNotice
import com.novelrealm.mobile.feature.messages.conversation.ConversationUiState
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import com.novelrealm.mobile.testing.InMemoryTokenVault
import com.novelrealm.mobile.testing.unusedApi
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationCommandsTest {
    private val chat = DirectConversationResponse(false, 1, null,
        DirectMemberResponse(avatarUrl = null, id = 2, pseudo = "Reader"),
        false, false, ConversationStatus.ACTIVE, 0)
    private var state = ConversationUiState(chat = chat)
    private val forgotten = mutableListOf<Long>()

    @Test
    fun aConfirmedBlockExitsWithoutASuccessNotice() = runTest {
        val blocked = mutableListOf<Long>()
        val commands = commands(backgroundScope) { blocked.add(it) }

        commands.run(ConversationAction.Block)

        assertEquals(listOf(chat.member.id), blocked)
        assertEquals(listOf(chat.member.id), forgotten)
        assertEquals(ConversationExit.Blocked, state.exit)
        assertEquals(emptyList<ConversationNotice>(), state.notices)
        assertFalse(state.blocking)
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun blockingInTheConversationAlsoFiltersSuggestionsAlreadyInFlight() = runTest {
        val answer = CompletableDeferred<CursorPageResponseMemberSuggestionResponse>()
        val suggestions = object : MemberSuggestionApi by unusedApi() {
            override suspend fun suggestions(cursor: String?, limit: Int?) = answer.await()
        }

        val relationships = relationships(suggestions) {}
        val deck = SuggestionDeck(SuggestionSource(2), relationships, backgroundScope)
        val reader = MemberApiFixture().reader
        val blocked = MemberSuggestionResponse(member = reader.copy(id = chat.member.id), reason = null)
        val other = MemberSuggestionResponse(member = reader, reason = null)
        runCurrent()

        commands(backgroundScope, relationships).run(ConversationAction.Block)
        runCurrent()
        answer.complete(CursorPageResponseMemberSuggestionResponse(listOf(blocked, other), null))
        runCurrent()

        assertTrue(deck.uiState.value.loaded)
        assertEquals(listOf(other), deck.uiState.value.rows)
    }

    @Test
    fun aFailedBlockKeepsTheConversationOpenAndShowsTheError() = runTest {
        val commands = commands(backgroundScope) { throw IOException("offline") }

        commands.run(ConversationAction.Block)

        assertNull(state.exit)
        assertEquals(emptyList<Long>(), forgotten)
        assertEquals(1, state.notices.size)
        assertFalse(state.blocking)
    }

    private fun commands(scope: CoroutineScope, onBlock: (Long) -> Unit) =
        commands(scope, relationships(unusedApi(), onBlock))

    private fun relationships(suggestions: MemberSuggestionApi, onBlock: (Long) -> Unit): RelationshipRepository {
        val safety = object : MemberSafetyApi by unusedApi<MemberSafetyApi>() {
            override suspend fun block(memberId: Long) = onBlock(memberId)
        }

        return RelationshipRepository(unusedApi(), safety, suggestions) { forgotten += it }
    }

    private fun commands(scope: CoroutineScope, relationships: RelationshipRepository): ConversationCommands {
        val session = SessionStore(TokenStore(InMemoryTokenVault()) { InMemorySharedPreferences() })
        val directory = MessageDirectoryRepository(unusedApi(), unusedApi(), relationships, unusedApi(), session,
            MemberRepository(unusedApi(), unusedApi()))
        val updates = ConversationUpdates({ state }, { state = it(state) })

        return ConversationCommands(updates, MessageRepository(unusedApi(), unusedApi()), directory, scope)
    }
}
