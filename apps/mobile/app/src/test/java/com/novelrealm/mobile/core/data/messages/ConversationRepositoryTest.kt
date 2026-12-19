package com.novelrealm.mobile.core.data.messages

import com.novelrealm.client.api.DirectConversationApi
import com.novelrealm.client.api.DirectConversationApi.FilterConversations
import com.novelrealm.client.model.ConversationStatus
import com.novelrealm.client.model.CursorPageResponseDirectConversationResponse
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.mobile.core.data.messagecache.CachedConversation
import com.novelrealm.mobile.core.data.messagecache.CachedInbox
import com.novelrealm.mobile.core.data.messagecache.MessagingCacheStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.unusedApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ConversationRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val cursors = mutableListOf<String?>()

    /** Three pages of two conversations, the cursor naming the next page. */
    private val api = object : DirectConversationApi by unusedApi<DirectConversationApi>() {
        override suspend fun conversations(filter: FilterConversations?, q: String?, cursor: String?, limit: Int?):
            CursorPageResponseDirectConversationResponse {
            cursors += cursor

            val page = cursor?.toInt() ?: 0
            val items = listOf(chat(page * 2L + 1), chat(page * 2L + 2))

            return CursorPageResponseDirectConversationResponse(items = items,
                nextCursor = (page + 1).takeIf { it < 3 }?.toString())
        }
    }

    private val repository = ConversationRepository(api)

    @Test
    fun aRefreshReadsAgainThePagesTheListAlreadyShowedAndStopsAtTheEnd() = runTest {
        val two = repository.firstPages(Mailbox.Inbox, "", depth = 2) as ApiResult.Success

        assertEquals(listOf(1L, 2L, 3L, 4L), two.data.items.map { it.id })
        assertEquals("2", two.data.nextCursor)

        cursors.clear()

        val all = repository.firstPages(Mailbox.Inbox, "", depth = 5) as ApiResult.Success

        assertEquals(listOf(null, "1", "2"), cursors)
        assertEquals(null, all.data.nextCursor)
    }

    @Test
    fun learningThatAPeerLeftAlsoUpdatesTheOfflineMailboxAndHistoryOfThisAccount() = runTest {
        var account = 10L
        val cache = MessagingCacheStore(folder.root, { account }, Json, StandardTestDispatcher(testScheduler))
        val old = chat(1)
        val former = old.copy(member = old.member.copy(deleted = true, pseudo = "Deleted account"))
        val other = chat(2).copy(member = old.member.copy(id = 3))
        val remote = object : DirectConversationApi by unusedApi<DirectConversationApi>() {
            override suspend fun conversation(id: Long) = former
        }

        cache.saveInbox(CachedInbox(listOf(old, other)))
        cache.saveConversation(CachedConversation(old, emptyList(), before = 91))
        account = 11L
        cache.saveInbox(CachedInbox(listOf(other)))
        account = 10L

        ConversationRepository(remote, cache).get(old.id)

        assertEquals(listOf(former, other), cache.inbox()?.rows)
        assertEquals(CachedConversation(former, emptyList(), before = 91), cache.conversation(old.id))
        account = 11L
        assertEquals(listOf(other), cache.inbox()?.rows)
    }

    private fun chat(id: Long) = DirectConversationResponse(false, id, null,
        DirectMemberResponse(avatarUrl = null, id = 2, pseudo = "Reader"), false, false, ConversationStatus.ACTIVE, 0)
}
