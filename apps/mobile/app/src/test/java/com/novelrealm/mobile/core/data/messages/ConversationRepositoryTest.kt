package com.novelrealm.mobile.core.data.messages

import com.novelrealm.client.api.DirectConversationApi
import com.novelrealm.client.api.DirectConversationApi.FilterConversations
import com.novelrealm.client.model.ConversationStatus
import com.novelrealm.client.model.CursorPageResponseDirectConversationResponse
import com.novelrealm.client.model.DirectConversationResponse
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.testing.unusedApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationRepositoryTest {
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

    private fun chat(id: Long) = DirectConversationResponse(false, id, null,
        DirectMemberResponse(avatarUrl = null, id = 2, pseudo = "Reader"), false, false, ConversationStatus.ACTIVE, 0)
}
