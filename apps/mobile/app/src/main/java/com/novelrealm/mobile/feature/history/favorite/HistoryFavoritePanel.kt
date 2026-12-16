// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, the DuplicateManga and ChangeCategory dialogs of
// app/src/main/java/eu/kanade/tachiyomi/ui/history/HistoryTab.kt.
// Modified for Novel Realm: a panel with its own view model; the migration a duplicate offers opens the search of
// its migration, as the novel page and Explorer do.
package com.novelrealm.mobile.feature.history.favorite

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.ui.category.ChangeCategoryActions
import com.novelrealm.mobile.core.ui.category.ChangeCategoryDialog
import com.novelrealm.mobile.core.ui.category.DuplicateNovelActions
import com.novelrealm.mobile.core.ui.category.DuplicateNovelDialog
import kotlinx.coroutines.flow.first

/** The heart of a reading: the novel joins the library, after the member chose its categories or saw its duplicates. */
@Composable
internal fun HistoryFavoritePanel(
    novelId: Long,
    links: HistoryFavoriteLinks,
    modifier: Modifier = Modifier,
    viewModel: HistoryFavoriteViewModel = viewModel(key = "history-favorite-$novelId",
        factory = HistoryFavoriteViewModel.factory(novelId)),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val done by rememberUpdatedState(links.onDone)

    // A dialog closes itself before it confirms, in one tap: the state flow keeps only the work that follows, so the
    // panel ends once nothing is left to ask or to write.
    LaunchedEffect(viewModel) {
        viewModel.onAction(HistoryFavoriteAction.Start)
        viewModel.uiState.first { it == HistoryFavoriteUiState.Done }
        done()
    }

    HistoryFavoriteDialogs(ui, viewModel::onAction, links, modifier)
}

@Composable
private fun HistoryFavoriteDialogs(ui: HistoryFavoriteUiState, onAction: (HistoryFavoriteAction) -> Unit,
    links: HistoryFavoriteLinks, modifier: Modifier = Modifier) {
    val dismiss = { onAction(HistoryFavoriteAction.Dismiss) }

    when (ui) {
        is HistoryFavoriteUiState.Duplicates -> DuplicateNovelDialog(ui.duplicates, DuplicateNovelActions(
            onDismissRequest = dismiss,
            onConfirm = { onAction(HistoryFavoriteAction.AddAnyway) },
            onOpenNovel = links.onOpenNovel,
            onMigrate = links.onMigrate,
        ), modifier)
        is HistoryFavoriteUiState.AskCategories -> ChangeCategoryDialog(ui.selection, ChangeCategoryActions(
            onDismissRequest = dismiss,
            onEditCategories = links.onOpenCategories,
            onConfirm = { include, _ -> onAction(HistoryFavoriteAction.ConfirmCategories(include)) },
        ), modifier)
        HistoryFavoriteUiState.Working, HistoryFavoriteUiState.Done -> Unit
    }
}
