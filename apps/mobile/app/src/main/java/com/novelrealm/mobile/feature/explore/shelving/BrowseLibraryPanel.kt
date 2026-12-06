// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.shelving

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfChoice
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfChoiceDialog

@Composable
internal fun BrowseLibraryPanel(onEditShelves: () -> Unit,
    model: BrowseLibraryViewModel = viewModel(factory = BrowseLibraryViewModel.Factory),
    content: @Composable (BrowseMembership) -> Unit) {
    val state by model.uiState.collectAsStateWithLifecycle()
    ReloadEffect { model.onAction(BrowseLibraryAction.Refresh) }

    val notices = NrNoticeQueue(state.notices) { id, _ ->
        model.onAction(BrowseLibraryAction.Finish(id))
    }

    content(BrowseMembership(state.ids, notices) { id, _ -> model.onAction(BrowseLibraryAction.Toggle(id)) })
    state.picker?.let { picker ->
        key(picker.book) {
            ShelfChoiceDialog(ShelfChoice(picker.choices.shelves, emptySet(), !picker.saving),
                onConfirm = { model.onAction(BrowseLibraryAction.Choose(it.toList())) },
                onDismiss = { model.onAction(BrowseLibraryAction.Dismiss) }, onManage = onEditShelves)
        }
    }
}
