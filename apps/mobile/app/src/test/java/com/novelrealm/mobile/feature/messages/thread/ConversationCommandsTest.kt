package com.novelrealm.mobile.feature.messages.thread

import com.novelrealm.client.api.MemberSafetyApi
import com.novelrealm.client.model.ConversationStatus
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.messages.MessageDirectoryRepository
import com.novelrealm.mobile.core.data.messages.MessageRepository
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ConversationCommandsTest {
    private val chat = DirectConversationResponse(false, 1, null,
        DirectMemberResponse(avatarUrl = null, id = 2, pseudo = "Reader"),
        false, false, ConversationStatus.ACTIVE, 0)
    private var state = ConversationUiState(chat = chat)

    @Test
    fun aConfirmedBlockExitsWithoutASuccessNotice() = runTest {
        val blocked = mutableListOf<Long>()
        val commands = commands(backgroundScope) { blocked.add(it) }

        commands.run(ConversationAction.Block)

        assertEquals(listOf(chat.member.id), blocked)
        assertEquals(ConversationExit.Blocked, state.exit)
        assertEquals(emptyList<ConversationNotice>(), state.notices)
        assertFalse(state.blocking)
    }

    @Test
    fun aFailedBlockKeepsTheConversationOpenAndShowsTheError() = runTest {
        val commands = commands(backgroundScope) { throw IOException("offline") }

        commands.run(ConversationAction.Block)

        assertNull(state.exit)
        assertEquals(1, state.notices.size)
        assertFalse(state.blocking)
    }

    private fun commands(scope: CoroutineScope, onBlock: (Long) -> Unit): ConversationCommands {
        val safety = object : MemberSafetyApi by unusedApi<MemberSafetyApi>() {
            override suspend fun block(memberId: Long) = onBlock(memberId)
        }

        val session = SessionStore(TokenStore(InMemoryTokenVault()) { InMemorySharedPreferences() })
        val directory = MessageDirectoryRepository(unusedApi(), unusedApi(), safety, unusedApi(), session,
            MemberRepository(unusedApi(), unusedApi()))
        val updates = ConversationUpdates({ state }, { state = it(state) })

        return ConversationCommands(updates, MessageRepository(unusedApi(), unusedApi()), directory, scope)
    }
}
