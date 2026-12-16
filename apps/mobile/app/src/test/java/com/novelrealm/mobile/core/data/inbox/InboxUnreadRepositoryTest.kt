package com.novelrealm.mobile.core.data.inbox

import com.novelrealm.client.model.NotificationReadResponse
import com.novelrealm.client.model.SocialInboxResponse
import com.novelrealm.client.model.SourceKind
import com.novelrealm.mobile.core.data.notification.FakeNotificationApi
import com.novelrealm.mobile.core.data.notification.NotificationRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.inbox.feed.inboxNotice
import com.novelrealm.mobile.testing.InMemorySharedPreferences
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxUnreadRepositoryTest {
    private val storage = InMemorySharedPreferences()
    private var member = "first"
    private val store = InboxUnreadStore(storage) { member }
    private val recent = inboxNotice("social-1").copy(read = true)
    private val older = inboxNotice("bell-5").copy(read = true)
    private var lastPage = listOf(older)

    private val api = FakeNotificationApi().apply {
        onInbox = { unread, cursor, _ ->
            val rows = if (cursor == null) listOf(recent) else lastPage
            SocialInboxResponse(rows.filter { !unread || !it.read }, if (cursor == null) "next" else null,
                lastPage.count { !it.read }.toLong())
        }
    }

    private fun repository() = InboxUnreadRepository(api, store)

    @Test
    fun reopeningTheInboxFindsAnOlderUnreadRowAndKeepsTheAccountsSeparate() = runTest {
        repository().markUnread(older.id)

        val next = repository().page(true, null)

        assertEquals(listOf(older.copy(read = false)), next.items)
        assertEquals(1L, next.unreadCount)
        member = "second"
        assertTrue(repository().page(true, null).items.isEmpty())
        member = "first"
        repository().acknowledge(older.id)
        assertTrue(store.snapshot().ids.isEmpty())
    }

    @Test
    fun hiddenAndAlreadyUnreadTargetsNeverInflateTheBadge() = runTest {
        val inbox = repository()
        inbox.markUnread(older.id)
        inbox.markUnread("unavailable")
        lastPage = listOf(older.copy(read = false))

        val page = inbox.page(false, null)

        assertEquals(1L, page.unreadCount)
        assertFalse(store.snapshot().ids.contains(older.id))
        assertTrue(store.snapshot().ids.isEmpty())
    }

    @Test
    fun readingACommentClearsAllItsOverridesAndPreservesTheSameIdInAnotherCommentSource() = runTest {
        val mention = older.copy(id = "bell-6", kind = "MENTION")
        val passage = older.copy(id = "bell-7", commentKind = "PASSAGE_COMMENT")
        val otherComment = older.copy(id = "bell-8", commentId = requireNotNull(older.commentId) + 1)
        lastPage = listOf(older, mention, passage, otherComment)

        val receipts = repository()
        val notifications = NotificationRepository(api, receipts)
        lastPage.forEach { receipts.markUnread(it.id) }
        notifications.unreadCount()

        api.onMarkCommentRead = { kind, id ->
            assertEquals(SourceKind.CHAPTER_COMMENT, kind)
            assertEquals(older.commentId, id)
            NotificationReadResponse(0, 0)
        }

        val result = notifications.markCommentRead(SourceKind.CHAPTER_COMMENT, requireNotNull(older.commentId))

        assertEquals(ApiResult.Success(NotificationReadResponse(0, 2)), result)
        assertEquals(2L, notifications.unread.value)
        assertEquals(listOf(passage.id, otherComment.id), receipts.page(true, null).items.map { it.id })
        assertEquals(setOf(passage.id, otherComment.id), store.snapshot().ids)
    }

    @Test
    fun aReadThatMarksNothingKeepsTheInboxCountWithoutAskingIt() = runTest {
        var pages = 0
        api.onInbox = { _, _, _ ->
            pages++
            SocialInboxResponse(emptyList(), null, 9)
        }

        api.onMarkCommentRead = { _, _ -> NotificationReadResponse(0, 2) }

        val notifications = NotificationRepository(api, repository())
        notifications.unreadCount()

        val result = notifications.markCommentRead(SourceKind.CHAPTER_COMMENT, 70)

        assertEquals(ApiResult.Success(NotificationReadResponse(0, 9)), result)
        assertEquals(9L, notifications.unread.value)
        assertEquals(1, pages)
    }

    @Test
    fun aReadThatMarksANotificationTakesTheInboxCountNotTheBellCountOfTheAnswer() = runTest {
        api.onInbox = { _, _, _ -> SocialInboxResponse(emptyList(), null, 8) }
        api.onMarkCommentRead = { _, _ -> NotificationReadResponse(1, 2) }

        val notifications = NotificationRepository(api, repository())

        val result = notifications.markCommentRead(SourceKind.CHAPTER_COMMENT, 4)

        assertEquals(ApiResult.Success(NotificationReadResponse(1, 8)), result)
        assertEquals(8L, notifications.unread.value)
    }

    @Test
    fun readingACommentClearsOnlyItsNoticesAfterTheServerAcceptsTheRead() = runTest {
        val other = older.copy(id = "bell-6", commentId = requireNotNull(older.commentId) + 1)
        val reply = older.copy(id = "bell-7", kind = "MENTION", commentId = null, commentKind = null)
        lastPage = listOf(older, other, reply)

        val receipts = repository()
        val notifications = NotificationRepository(api, receipts)
        val commentId = requireNotNull(older.commentId)
        lastPage.forEach { receipts.markUnread(it.id) }

        api.onMarkCommentRead = { _, _ -> throw IOException("offline") }
        assertTrue(notifications.markCommentRead(SourceKind.CHAPTER_COMMENT, commentId) is ApiResult.Error)
        assertEquals(lastPage.map { it.id }.toSet(), store.snapshot().ids)
        api.onMarkCommentRead = { _, id ->
            assertEquals(older.commentId, id)
            NotificationReadResponse(0, 0)
        }

        assertEquals(ApiResult.Success(NotificationReadResponse(0, 2)),
            notifications.markCommentRead(SourceKind.CHAPTER_COMMENT, commentId))
        assertEquals(2L, notifications.unread.value)
        assertEquals(listOf(other.id, reply.id), receipts.page(true, null).items.map { it.id })
        assertEquals(setOf(other.id, reply.id), store.snapshot().ids)
    }
}
