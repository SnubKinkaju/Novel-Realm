package com.novelrealm.mobile.feature.member.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.appbar.PillSearchBar
import com.novelrealm.mobile.core.designsystem.appbar.PillSearchOptions
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.ui.noticequeue.memberNotice
import com.novelrealm.mobile.core.ui.noticequeue.memberNotices

/**
 * « Rechercher des lecteurs »: the field is open in the bar from the start; before typing, the faces of the readers
 * opened lately and readers suggested with their reason; while typing, the members whose pseudo matches, ranked by the
 * server.
 */
@Composable
fun ReaderSearchScreen(navigation: ReaderSearchNavigation, modifier: Modifier = Modifier,
    viewModel: ReaderSearchViewModel = viewModel(factory = ReaderSearchViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val send = viewModel::onAction
    val notices = state.notices.map { memberNotice(it.id, it.message, it.undo != null) }
    val queue = memberNotices(notices) { id, undo -> send(ReaderSearchAction.NoticeHandled(id, undo)) }
    val options = PillSearchOptions("Rechercher des lecteurs", navigation.onBack)

    NrScreen(NrFrame.Detail(), NrScreenFeedback(notices = queue), modifier) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PillSearchBar(state.query, { send(ReaderSearchAction.Query(it)) }, options)
            ReaderSearchBody(state, ReaderSearchEvents(send, navigation))
        }
    }
}
