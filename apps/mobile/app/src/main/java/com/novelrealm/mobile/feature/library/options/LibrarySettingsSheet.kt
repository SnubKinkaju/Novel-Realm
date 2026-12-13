// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.

package com.novelrealm.mobile.feature.library.options

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.sheet.TabbedDialog
import com.novelrealm.mobile.core.designsystem.sheet.TabbedDialogPaddings
import com.novelrealm.mobile.feature.library.overview.LibraryAction
import com.novelrealm.mobile.feature.library.overview.LibraryUiState

private val settingsTabs = listOf(R.string.common_filter_label, R.string.library_sort_label,
    R.string.common_display_label)

@Composable
internal fun LibrarySettingsSheet(state: LibraryUiState, onClose: () -> Unit, send: (LibraryAction) -> Unit) {
    val titles = settingsTabs.map { stringResource(it) }
    TabbedDialog(onDismissRequest = onClose, tabTitles = titles) { index ->
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical =
            TabbedDialogPaddings.Vertical)) {
            when (index) {
                0 -> {
                    DownloadedFilterItem(state.downloads) { send(LibraryAction.Downloads(it)) }
                    FilterOptions(state.criteria) { send(LibraryAction.Browse(it)) }
                }
                1 -> SortOptions(state.criteria) { send(LibraryAction.Browse(it)) }
                else -> DisplayOptions(state.display) { send(LibraryAction.ChangeDisplay(it)) }
            }
        }
    }
}
