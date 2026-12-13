package com.novelrealm.mobile.core.ui.noticequeue

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeferredCommitsTest {
    private val committed = mutableListOf<Long>()
    private var pending: List<PendingCommit<Long>> = emptyList()

    private fun TestScope.commits(): Pair<CoroutineScope, DeferredCommits<Long>> {
        val scope = CoroutineScope(coroutineContext + Job() + UnconfinedTestDispatcher(testScheduler))

        return scope to DeferredCommits(scope) { pending = it }
    }

    private fun DeferredCommits<Long>.remove(id: Long) = stage(id, "Commentaire supprimé") { committed += id }

    @Test
    fun aNoticeThatEndsWithoutAnnulerSendsTheRemoval() = runTest {
        val (_, removals) = commits()

        removals.remove(5)
        assertEquals(listOf(5L), pending.map { it.key })
        assertEquals(UiText.Resource(R.string.common_undo), pending.single().notice.actionLabel)
        assertTrue(removals.resolve(pending.single().notice.id, undo = false))

        assertEquals(listOf(5L), committed)
        assertEquals(emptyList<PendingCommit<Long>>(), pending)
    }

    @Test
    fun annulerTakesTheRemovalBackAndSendsNothing() = runTest {
        val (scope, removals) = commits()

        removals.remove(5)
        removals.resolve(pending.single().notice.id, undo = true)
        scope.cancel()

        assertEquals(emptyList<Long>(), committed)
        assertEquals(emptyList<PendingCommit<Long>>(), pending)
        assertFalse(removals.resolve("unknown", undo = false))
    }

    @Test
    fun leavingTheScreenSendsEveryRemovalStillWaiting() = runTest {
        val (scope, removals) = commits()

        removals.remove(5)
        removals.remove(6)
        scope.cancel()

        assertEquals(listOf(5L, 6L), committed)
    }

    @Test
    fun commitAllSendsWhatWaitsWithoutEndingTheScope() = runTest {
        val (_, removals) = commits()

        removals.remove(5)
        removals.commitAll()
        removals.remove(6)

        assertEquals(listOf(5L), committed)
        assertEquals(listOf(6L), pending.map { it.key })
    }

    @Test
    fun aSecondRemovalOfAKeyStillWaitingIsSentOnce() = runTest {
        val (_, removals) = commits()

        removals.remove(5)

        val first = pending.single().notice.id
        removals.remove(5)
        removals.resolve(first, undo = false)

        assertEquals(listOf(5L), committed)
        assertEquals(emptyList<PendingCommit<Long>>(), pending)
    }
}
