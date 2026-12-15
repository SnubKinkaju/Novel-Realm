package com.novelrealm.mobile.feature.library.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.text.UiText
import kotlinx.coroutines.flow.drop

/**
 * Hands [content] the requests of an update. [onNotice] hears what to tell of each request, and [onUpdateEnd] each
 * update that ends while the screen shows, after which the library loads again for its new chapters.
 */
@Composable
internal fun LibraryUpdatePanel(
    onNotice: (UiText) -> Unit,
    onUpdateEnd: () -> Unit,
    model: LibraryUpdateViewModel = viewModel(factory = LibraryUpdateViewModel.Factory),
    content: @Composable ((LibraryUpdateAction) -> Unit) -> Unit,
) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val tell by rememberUpdatedState(onNotice)
    val end by rememberUpdatedState(onUpdateEnd)
    val send: (LibraryUpdateAction) -> Unit = remember(model) { { action -> model.onAction(action) } }

    SideEffect(state.notice) {
        state.notice?.let { notice ->
            tell(notice)
            model.onAction(LibraryUpdateAction.NoticeShown)
        }
    }

    LaunchedEffect(model) { snapshotFlow { state.ended }.drop(1).collect { end() } }

    content(send)
}
