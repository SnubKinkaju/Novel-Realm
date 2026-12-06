package com.novelrealm.mobile.core.data.inbox

import com.novelrealm.client.api.SocialInboxApi
import com.novelrealm.client.model.NotificationReadResponse
import com.novelrealm.client.model.SocialInboxResponse
import com.novelrealm.client.model.SocialNoticeResponse
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val PAGE_SIZE = 20

/** The API supports marking notifications read. Marking one unread again is local to this installation. */
class InboxUnreadRepository(private val inbox: SocialInboxApi,
    private val store: InboxUnreadStore) {
    private val writes = Mutex()

    internal suspend fun page(unread: Boolean, cursor: String?, limit: Int = PAGE_SIZE): SocialInboxResponse =
        writes.withLock { loadPage(unread, cursor, limit) }

    private suspend fun loadPage(unread: Boolean, cursor: String?, limit: Int): SocialInboxResponse {
        val marks = store.snapshot()

        if (marks.ids.isEmpty()) return inbox.notifications(unread, cursor, limit)

        var page = inbox.notifications(false, cursor, limit)
        val active = markedRows(marks, page.takeIf { cursor == null }).filter { it.read }.map { it.id }.toSet()
        store.change(marks, remove = marks.ids - active)

        while (true) {
            val rows = page.items.map { if (it.id in active) it.copy(read = false) else it }
                .filter { !unread || !it.read }
            val next = page.nextCursor

            if (rows.isNotEmpty() || next == null || !unread) {
                return page.copy(items = rows, unreadCount = page.unreadCount + active.size)
            }

            page = inbox.notifications(false, next, limit)
        }
    }

    private suspend fun markedRows(marks: InboxUnreadStore.Snapshot, first: SocialInboxResponse? = null):
        List<SocialNoticeResponse> {
        if (marks.ids.isEmpty()) return emptyList()

        val found = mutableMapOf<String, SocialNoticeResponse>()
        var page = first ?: inbox.notifications(false, null, PAGE_SIZE)

        while (true) {
            page.items.filter { it.id in marks.ids }.associateByTo(found) { it.id }

            val next = page.nextCursor

            if (next == null || found.size == marks.ids.size) break
            page = inbox.notifications(false, next, PAGE_SIZE)
        }

        return found.values.toList()
    }

    internal suspend fun markUnread(id: String) = writes.withLock {
        store.change(store.snapshot(), add = setOf(id))
    }

    internal suspend fun acknowledge(id: String?, write: suspend () -> Unit = {
        if (id == null) inbox.markAllRead() else inbox.markRead(id)
    }) = writes.withLock {
        val marks = store.snapshot()
        write()
        store.change(marks, remove = id?.let(::setOf) ?: marks.ids)
    }

    internal suspend fun readTarget(matches: (SocialNoticeResponse) -> Boolean,
        write: suspend () -> NotificationReadResponse): TargetRead = writes.withLock {
        val marks = store.snapshot()
        val matchingIds = markedRows(marks).filter(matches).map { it.id }.toSet()
        val response = write()
        store.change(marks, remove = matchingIds)

        val cleared = matchingIds.isNotEmpty()
        // The answer counts the bell alone and the badge the whole inbox, asked again only when the read changed it.
        val count = if (response.marked > 0 || cleared) loadPage(false, null, 1).unreadCount else null

        TargetRead(response, cleared, count)
    }

    /** [inboxCount] is null when the read left the inbox as it was. */
    internal data class TargetRead(val response: NotificationReadResponse, val clearedOverride: Boolean,
        val inboxCount: Long?)
}
