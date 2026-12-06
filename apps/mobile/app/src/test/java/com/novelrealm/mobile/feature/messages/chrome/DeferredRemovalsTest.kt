package com.novelrealm.mobile.feature.messages.chrome

import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeferredRemovalsTest {
    private val first = DeferredRemoval(7L, "Conversation supprimée", "a")

    @Test
    fun theSnackbarsEndSendsTheRemovalAndUndoRestoresIt() {
        val pending = listOf(first)

        assertEquals(RemovalOutcome<Long>(emptyList(), commit = 7), pending.resolve("a", NrNoticeResult.Expired))
        assertEquals(RemovalOutcome<Long>(emptyList(), commit = 7), pending.resolve("a", NrNoticeResult.Dismissed))
        assertEquals(RemovalOutcome<Long>(emptyList(), restored = 7), pending.resolve("a", NrNoticeResult.Performed))
        assertEquals(RemovalOutcome(pending), pending.resolve("unknown", NrNoticeResult.Expired))
    }

    @Test
    fun aSecondRemovalOfTheSameTargetCommitsTheFirst() {
        val other = DeferredRemoval(8L, "Demande refusée", "b")
        val again = DeferredRemoval(7L, "Conversation supprimée", "c")
        val added = listOf(first).defer(other)
        val replaced = added.pending.defer(again)

        assertNull(added.commit)
        assertEquals(listOf(first, other), added.pending)
        assertEquals(7L, replaced.commit)
        assertEquals(listOf(other, again), replaced.pending)
        assertEquals(setOf(7L, 8L), replaced.pending.targets())
        assertEquals("Annuler", again.notice.actionLabel)
    }
}
