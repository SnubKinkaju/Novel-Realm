package com.novelrealm.mobile.feature.settings.blocked

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.MemberSummaryResponse
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.noticequeue.memberNotice
import com.novelrealm.mobile.core.ui.noticequeue.memberNotices
import com.novelrealm.mobile.core.ui.paging.LoadMoreEffect
import com.novelrealm.mobile.core.ui.person.PersonRow
import com.novelrealm.mobile.core.ui.person.PersonRowEvents
import com.novelrealm.mobile.core.ui.person.PersonRowSpec
import com.novelrealm.mobile.core.ui.person.PersonTrailing
import com.novelrealm.mobile.core.ui.person.identity

/** « Membres bloqués », from the privacy settings: each member with « Débloquer », as Instagram lists them. */
@Composable
internal fun BlockedMembersScreen(navigation: BlockedMembersNavigation, modifier: Modifier = Modifier,
    viewModel: BlockedMembersViewModel = viewModel(factory = BlockedMembersViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val send = viewModel::onAction
    val list = rememberLazyListState()
    val notices = state.notices.map { memberNotice(it.id, it.message, it.undo != null) }
    val queue = memberNotices(notices) { id, undo -> send(BlockedMembersAction.NoticeHandled(id, undo)) }
    ReloadEffect { send(BlockedMembersAction.Load) }

    if (state.cursor != null && !state.loading) LoadMoreEffect(list) { send(BlockedMembersAction.More) }

    NrScreen(NrFrame.Detail(NrTopBarSpec(stringResource(R.string.settings_blocked_members_title), navigation.onBack)),
        NrScreenFeedback(blockedPhase(state) { send(BlockedMembersAction.Load) }, notices = queue), modifier) {
        LazyColumn(Modifier.fillMaxSize(), list, it) {
            items(state.members, key = { member -> member.id }) { member ->
                BlockedRow(member, { navigation.onProfile(member.id) }) {
                    send(BlockedMembersAction.Unblock(member))
                }
            }
        }
    }
}

@Composable
private fun BlockedRow(member: MemberSummaryResponse, open: () -> Unit, unblock: () -> Unit) {
    val trailing = PersonTrailing.Pill(stringResource(R.string.settings_unblock_label),
        stringResource(R.string.settings_unblock_member_label, member.pseudo))

    PersonRow(PersonRowSpec(member.identity(), trailing = trailing), PersonRowEvents(open, follow = unblock))
}

@Composable
private fun blockedPhase(state: BlockedMembersUiState, retry: () -> Unit): NrPhase {
    val error = state.error

    return when {
        state.members.isNotEmpty() -> NrPhase.Content
        state.loading -> NrPhase.Loading(NrSkeletonPattern.Row)
        error != null -> NrPhase.Error(NrMessage(stringResource(R.string.settings_blocked_load_error),
            error.toUiText().resolve(), NrMessageActionSpec(stringResource(R.string.common_retry), retry)))
        else -> NrPhase.Empty(NrMessage(stringResource(R.string.settings_blocked_empty_title),
            stringResource(R.string.settings_blocked_empty_message)))
    }
}
