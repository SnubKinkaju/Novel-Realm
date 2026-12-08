package com.novelrealm.mobile.core.designsystem.notice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NrNoticeQueueTest {
    private val first = NrNotice("first", "Lecture retirée", "Annuler")
    private val second = NrNotice("second", "Lecture retirée", "Annuler")
    private val queue = NrNoticeQueue(listOf(first, second, first)) { _, _ -> }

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
    fun anActionGetsSixSecondsBeforeTheAccessibilityAdjustment() {
        assertEquals(6_000L, first.durationMillis)
        assertEquals(4_000L, first.copy(actionLabel = null).durationMillis)
    }
}
