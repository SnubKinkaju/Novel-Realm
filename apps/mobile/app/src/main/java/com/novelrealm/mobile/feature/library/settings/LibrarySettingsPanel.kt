// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/library/LibrarySettingsDialog.kt.
// Modified for Novel Realm: the panel obtains its own view model and reads one state; the pages in their own file.
package com.novelrealm.mobile.feature.library.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.designsystem.sheet.TabbedDialog
import com.novelrealm.mobile.core.designsystem.sheet.TabbedDialogPaddings

private const val FILTER_PAGE = 0
private const val SORT_PAGE = 1

/** The sheet of the library: Mihon's filters, the order of [category], and the display of the pages. */
@Composable
fun LibrarySettingsPanel(category: Category?, onDismissRequest: () -> Unit, modifier: Modifier = Modifier,
    viewModel: LibrarySettingsViewModel = viewModel(factory = LibrarySettingsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val titles = listOf(stringResource(R.string.common_filter_label), stringResource(R.string.library_sort_label),
        stringResource(R.string.common_display_label))

    TabbedDialog(onDismissRequest, titles, modifier) { page ->
        Column(Modifier.padding(vertical = TabbedDialogPaddings.Vertical).verticalScroll(rememberScrollState())) {
            when (page) {
                FILTER_PAGE -> FilterPage(state, viewModel::onAction)
                SORT_PAGE -> SortPage(category, viewModel::onAction)
                else -> DisplayPage(state, viewModel::onAction)
            }
        }
    }
}
