// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.shelving

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.data.sheetreport.SourcePage
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfChoice
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfChoiceDialog

/** The library around a browse of the sites: [content] shows the novels with their place in it. */
@Composable
internal fun BrowseLibraryPanel(model: BrowseLibraryViewModel = viewModel(factory = BrowseLibraryViewModel.Factory),
    content: @Composable (BrowseMembership) -> Unit) {
    val state = model.uiState.collectAsStateWithLifecycle()
    val membership = remember(model, state) { BrowseMembership(state, model::onAction) }

    ReloadEffect { model.onAction(BrowseLibraryAction.Refresh) }

    content(membership)
    ShelfPickerDialog(membership)
}

/** The place of the novel at [page]: its cover recomposes when that place changes, not when another novel's does. */
@Composable
internal fun BrowseMembership.rememberCover(page: SourcePage): State<CoverMembership> =
    remember(this, page) { derivedStateOf { cover(page) } }

@Composable
private fun ShelfPickerDialog(membership: BrowseMembership) {
    val picker = membership.picker ?: return

    key(picker.page) {
        ShelfChoiceDialog(ShelfChoice(picker.choices.shelves, emptySet(), !picker.saving),
            onConfirm = { membership.onAction(BrowseLibraryAction.Choose(it.present)) },
            onDismiss = { membership.onAction(BrowseLibraryAction.Dismiss) })
    }
}
