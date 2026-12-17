package com.novelrealm.mobile.core.designsystem.notice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NrNoticeQueueTest {
    private val first = NrNotice("first", "Lecture retirée", "Annuler")
    private val second = NrNotice("second", "Lecture retirée", "Annuler")
    private val queue = NrNoticeQueue(listOf(first, second, first)) { _, _ -> }

    @Test
    fun anEmptyQueueDoesNotShowABar() {
        val empty = NrNoticeQueue(emptyList()) { _, _ -> }

        assertNull(empty.next(emptyList()))
    }

    @Test
    fun identicalMessagesResolveInOperationOrder() {
        assertEquals(first, queue.next(emptyList()))
        assertEquals(second, queue.next(listOf(first.id)))
    }

    @Test
    fun aCompletedIdCannotBePresentedAgainWhileTheProducerRemovesIt() {
        assertNull(queue.next(listOf(first.id, second.id)))
    }

    @Test
    fun aNewNoticeWithTheSameTextCanStillBeShown() {
        val later = second.copy(id = "later")
        val changed = NrNoticeQueue(listOf(first, later)) { _, _ -> }

        assertEquals(later, changed.next(listOf(first.id)))
    }
}
