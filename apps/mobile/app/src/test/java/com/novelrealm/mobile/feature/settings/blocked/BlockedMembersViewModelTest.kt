package com.novelrealm.mobile.feature.settings.blocked

import com.novelrealm.mobile.core.network.ApiErrorKind
import com.novelrealm.mobile.core.data.account.MEMBER_ID
import com.novelrealm.mobile.core.data.account.MemberApiFixture
import com.novelrealm.mobile.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class BlockedMembersViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val api = MemberApiFixture()

    private fun BlockedMembersViewModel.ids() = uiState.value.members.map { it.id }

    private fun shownList() = BlockedMembersViewModel(api.relationships).apply { onAction(BlockedMembersAction.Load) }

    @Test
    fun unblockingTakesTheRowAwayWithoutANoticeAndSurvivesReload() = runTest {
        api.blocked = true

        val list = shownList()
        assertEquals(listOf(MEMBER_ID), list.ids())

        list.onAction(BlockedMembersAction.Unblock(list.uiState.value.members.single()))
        assertEquals(emptyList<Long>(), list.ids())
        assertFalse(api.blocked)

        assertTrue(list.uiState.value.notices.isEmpty())

        list.onAction(BlockedMembersAction.Load)

        assertTrue(list.ids().isEmpty())
        assertFalse(list.uiState.value.loading)
        assertNull(list.uiState.value.error)
    }

    @Test
    fun aRefusedUnblockPutsTheRowBackAndReportsTheFailureOnce() = runTest {
        api.blocked = true
        api.unblockFailure = IOException("offline")

        val list = shownList()

        list.onAction(BlockedMembersAction.Unblock(list.uiState.value.members.single()))

        assertEquals(listOf(MEMBER_ID), list.ids())
        assertTrue(api.blocked)

        val notice = list.uiState.value.notices.single()

        assertEquals(ApiErrorKind.Connection, notice.error.kind)
        list.onAction(BlockedMembersAction.NoticeHandled(notice.id))
        assertTrue(list.uiState.value.notices.isEmpty())
    }

    @Test
    fun theListShownAgainLeavesOutAMemberUnblockedElsewhere() = runTest {
        api.blocked = true

        val list = shownList()

        api.blocked = false
        list.onAction(BlockedMembersAction.Load)

        assertEquals(emptyList<Long>(), list.ids())
    }

    @Test
    fun aListWithoutBlockedMembersEndsItsLoadingEmpty() = runTest {
        val list = shownList()

        assertEquals(emptyList<Long>(), list.ids())
        assertFalse(list.uiState.value.loading)
        assertNull(list.uiState.value.error)
    }
}
